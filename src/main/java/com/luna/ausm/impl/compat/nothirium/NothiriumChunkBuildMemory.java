package com.luna.ausm.impl.compat.nothirium;

import com.luna.ausm.impl.MainMod;
import java.util.Collections;
import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import meldexun.nothirium.api.renderer.chunk.IRenderChunkDispatcher;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;

/** Chooses how much memory Nothirium's chunk builds may use. */
public final class NothiriumChunkBuildMemory {
    /** A new set holds 10 MB. AUSM's larger shader vertices can make it grow further. */
    private static final long BYTES_PER_SET = 10L << 20;

    /** One per dispatcher, so reloading the renderer also restores a limit that was lowered by a shortage. */
    private static final Map<IRenderChunkDispatcher, ChunkBuildLimiter> LIMITERS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private NothiriumChunkBuildMemory() {
    }

    public static ChunkBuildLimiter limiter(IRenderChunkDispatcher dispatcher, Queue<RegionRenderCacheBuilder> idleSets) {
        return LIMITERS.computeIfAbsent(dispatcher, ignored -> new ChunkBuildLimiter(
                limit(Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory()),
                System::nanoTime,
                (limit, millis, cause) -> {
                    idleSets.clear();
                    MainMod.LOGGER.warn(
                            "Ran out of buffer memory while building chunks. Pausing chunk building for {} ms, then using at most {} buffer sets. "
                                    + "If this keeps happening, give the game more memory or lower the render distance. ({})",
                            millis, limit, cause.getMessage());
                }));
    }

    /** Enough sets to keep every worker busy between frames, within a quarter of the direct memory limit. */
    static int limit(int processors, long maxMemoryBytes) {
        // Unless it is set separately, the JVM's direct memory limit equals its maximum heap size.
        long affordable = maxMemoryBytes / 4L / BYTES_PER_SET;
        return (int) Math.max(8L, Math.min(Math.max(32L, processors * 4L), affordable));
    }
}
