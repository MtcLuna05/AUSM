package com.luna.ausm.impl.compat.nothirium;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Caps how many buffer sets chunk builds use at once, and pauses building when buffer memory runs out.
 *
 * <p>Each set holds at least 10 MB of direct memory until the render thread has uploaded it. Nothirium creates
 * another one whenever none is free, so fast workers can fill the whole direct memory limit. From then on every
 * attempt to enlarge a buffer forces a full garbage collection, which freezes the game, before it fails.</p>
 *
 * <p>Deliberately free of Minecraft and Nothirium types, so buffer hooks can use it without Nothirium installed.</p>
 */
public final class ChunkBuildLimiter {
    private static final int MIN_LIMIT = 4;
    private static final long FIRST_PAUSE_MILLIS = 1_000L;
    private static final long LONGEST_PAUSE_MILLIS = 32_000L;
    /** Longer than the longest pause, so a failure right after a pause still counts as the same shortage. */
    private static final long SHORTAGE_OVER_NANOS = TimeUnit.MINUTES.toNanos(2);
    private static final long RECHECK_MILLIS = 50L;

    private static final ThreadLocal<Build> CURRENT = new ThreadLocal<>();
    private static final Map<Object, Build> HOLDERS = Collections.synchronizedMap(new WeakHashMap<>());

    /** Called once per pause, on the thread whose allocation failed. */
    @FunctionalInterface
    public interface OutOfMemoryListener {
        void paused(int limit, long millis, OutOfMemoryError cause);
    }

    private final LongSupplier nanoClock;
    private final OutOfMemoryListener listener;
    private final Object allocationLock = new Object();

    // Guarded by this.
    private int limit;
    private int running;
    private int failures;
    private long pauseMillis;
    private long lastFailureNanos;
    private long pausedUntilNanos;

    public ChunkBuildLimiter(int limit, LongSupplier nanoClock, OutOfMemoryListener listener) {
        this.limit = Math.max(1, limit);
        this.nanoClock = nanoClock;
        this.listener = listener;
        this.pausedUntilNanos = nanoClock.getAsLong();
    }

    /**
     * Runs a build once a set is available. A build that runs out of buffer memory is started again after the
     * pause, so its section is never lost.
     *
     * @param mayWait must be false on the render thread: that is the thread that gives sets back
     */
    public <R> R run(BooleanSupplier cancelled, boolean mayWait, R cancelledResult, Supplier<R> work) {
        while (true) {
            Build build = start(cancelled, mayWait);
            if (build == null) {
                return cancelledResult;
            }
            CURRENT.set(build);
            try {
                return work.get();
            } catch (Throwable failure) {
                if (!build.outOfMemory) {
                    throw failure;
                }
            } finally {
                CURRENT.remove();
                if (!build.holdsSet) {
                    build.finish();
                }
            }
        }
    }

    /** Ties a buffer set to the current build, which then counts as running until the set is released. */
    public static void hold(Object bufferSet) {
        Build build = CURRENT.get();
        if (build != null) {
            build.holdsSet = true;
            HOLDERS.put(bufferSet, build);
        }
    }

    /** Call after the set is available for reuse, so the next build finds it instead of creating another. */
    public static void release(Object bufferSet) {
        Build build = HOLDERS.remove(bufferSet);
        if (build != null) {
            build.finish();
        }
    }

    /** Runs an allocation for the current build. Outside chunk builds this only runs the allocation. */
    public static <T> T allocate(Supplier<T> allocation) {
        Build build = CURRENT.get();
        return build == null || !build.mayWait ? allocation.get() : build.allocate(allocation);
    }

    /** Ends the current build if an allocation failed, even if another mod swallowed that error. */
    public static void stopIfOutOfMemory() {
        Build build = CURRENT.get();
        if (build != null && build.outOfMemory) {
            throw stopped();
        }
    }

    private static OutOfMemoryError stopped() {
        return new OutOfMemoryError("Chunk build stopped because buffer memory ran out");
    }

    private synchronized Build start(BooleanSupplier cancelled, boolean mayWait) {
        while (mayWait) {
            if (cancelled.getAsBoolean()) {
                notify(); // This thread may have used up the wake-up meant for another build.
                return null;
            }
            if (running < limit && pausedUntilNanos - nanoClock.getAsLong() <= 0L) {
                break;
            }
            try {
                // Timed, because nothing signals a cancelled build or the end of a pause.
                wait(RECHECK_MILLIS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                notify();
                return null;
            }
        }
        running++;
        return new Build(mayWait, failures);
    }

    private synchronized int failureCount() {
        return failures;
    }

    private void pause(OutOfMemoryError cause) {
        int newLimit;
        long millis;
        synchronized (this) {
            long now = nanoClock.getAsLong();
            boolean sameShortage = failures > 0 && now - lastFailureNanos < SHORTAGE_OVER_NANOS;
            pauseMillis = sameShortage ? Math.min(LONGEST_PAUSE_MILLIS, pauseMillis * 2L) : FIRST_PAUSE_MILLIS;
            lastFailureNanos = now;
            pausedUntilNanos = now + TimeUnit.MILLISECONDS.toNanos(pauseMillis);
            failures++;
            limit = Math.max(Math.min(MIN_LIMIT, limit), limit / 2);
            newLimit = limit;
            millis = pauseMillis;
        }
        listener.paused(newLimit, millis, cause);
    }

    private final class Build {
        private final boolean mayWait;
        private final int failuresAtStart;
        // Only touched by the building thread.
        private boolean holdsSet;
        private boolean outOfMemory;
        // Guarded by the limiter.
        private boolean finished;

        private Build(boolean mayWait, int failuresAtStart) {
            this.mayWait = mayWait;
            this.failuresAtStart = failuresAtStart;
        }

        private <T> T allocate(Supplier<T> allocation) {
            // One at a time, so a single failure stops every running build before it forces its own collection.
            synchronized (allocationLock) {
                if (outOfMemory || failureCount() != failuresAtStart) {
                    outOfMemory = true;
                    throw stopped();
                }
                try {
                    return allocation.get();
                } catch (OutOfMemoryError error) {
                    outOfMemory = true;
                    pause(error);
                    throw error;
                }
            }
        }

        private void finish() {
            synchronized (ChunkBuildLimiter.this) {
                if (!finished) {
                    finished = true;
                    running--;
                    ChunkBuildLimiter.this.notify();
                }
            }
        }
    }
}
