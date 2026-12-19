package com.luna.ausm.impl.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.luna.ausm.impl.compat.nothirium.ChunkBuildLimiter;
import com.luna.ausm.impl.compat.nothirium.NothiriumChunkBuildMemory;
import com.luna.ausm.impl.compat.nothirium.NothiriumRenderChunkCompileAccess;
import com.luna.ausm.impl.compat.nothirium.NothiriumRenderChunkTaskCompileHooks;
import com.luna.ausm.impl.pipeline.vertex.BlockRenderContext;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ForkJoinWorkerThread;
import meldexun.nothirium.api.renderer.chunk.IChunkRenderer;
import meldexun.nothirium.api.renderer.chunk.IRenderChunkDispatcher;
import meldexun.nothirium.api.renderer.chunk.RenderChunkTaskResult;
import meldexun.nothirium.mc.renderer.chunk.RenderChunk;
import meldexun.nothirium.renderer.chunk.AbstractRenderChunkTask;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes chunk builds share a limited number of buffer sets, and wait instead of retrying when memory runs out. */
@Mixin(targets = "meldexun.nothirium.mc.renderer.chunk.RenderChunkTaskCompile", remap = false)
public abstract class NothiriumChunkBuildMemoryMixin extends AbstractRenderChunkTask<RenderChunk> {
    @Shadow(remap = false)
    @Final
    private static BlockingQueue<RegionRenderCacheBuilder> BUFFER_QUEUE;

    private NothiriumChunkBuildMemoryMixin(IChunkRenderer<?> chunkRenderer, IRenderChunkDispatcher taskDispatcher,
                                           RenderChunk renderChunk) {
        super(chunkRenderer, taskDispatcher, renderChunk);
    }

    @WrapMethod(method = "compileSection()Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;", remap = false)
    private RenderChunkTaskResult ausm$buildWithinLimit(Operation<RenderChunkTaskResult> original) {
        // Only Nothirium's own workers may wait. The render thread is the one that gives sets back.
        boolean mayWait = Thread.currentThread() instanceof ForkJoinWorkerThread;
        return NothiriumChunkBuildMemory.limiter(taskDispatcher, BUFFER_QUEUE)
                .run(() -> canceled(), mayWait, RenderChunkTaskResult.CANCELLED, () -> original.call());
    }

    @WrapOperation(
            method = "compileSection()Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;",
            at = @At(value = "NEW", target = "()Lnet/minecraft/client/renderer/RegionRenderCacheBuilder;", remap = false),
            remap = false
    )
    private RegionRenderCacheBuilder ausm$createSet(Operation<RegionRenderCacheBuilder> original) {
        return ChunkBuildLimiter.allocate(() -> original.call());
    }

    @WrapMethod(
            method = "compileSection(Lnet/minecraft/client/renderer/RegionRenderCacheBuilder;)Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;",
            remap = false
    )
    private RenderChunkTaskResult ausm$buildWithSet(RegionRenderCacheBuilder set, Operation<RenderChunkTaskResult> original) {
        ChunkBuildLimiter.hold(set);
        try {
            return original.call(set);
        } catch (Throwable stopped) {
            // AUSM's own hooks only clean up after a normal return, and this worker will build again.
            NothiriumRenderChunkTaskCompileHooks.ausm$endSectionCompileCaches(
                    (NothiriumRenderChunkCompileAccess) (Object) this, set, null);
            BlockRenderContext.clear();
            throw stopped;
        }
    }

    @Inject(method = "renderBlockState", at = @At("HEAD"), remap = false)
    private void ausm$stopBeforeNextBlock(CallbackInfo ci) {
        ChunkBuildLimiter.stopIfOutOfMemory();
    }

    /** Covers a failure in the section's last block: an incomplete section must not be uploaded. */
    @Inject(
            method = "compileSection(Lnet/minecraft/client/renderer/RegionRenderCacheBuilder;)Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;",
            at = @At(
                    value = "INVOKE",
                    target = "Lmeldexun/nothirium/api/renderer/chunk/IRenderChunkDispatcher;runOnRenderThread(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;",
                    remap = false
            ),
            remap = false
    )
    private void ausm$stopBeforeUpload(CallbackInfoReturnable<RenderChunkTaskResult> cir) {
        ChunkBuildLimiter.stopIfOutOfMemory();
    }

    @Inject(method = "freeBuffer", at = @At("RETURN"), remap = false)
    private static void ausm$releaseSet(RegionRenderCacheBuilder set, CallbackInfo ci) {
        ChunkBuildLimiter.release(set);
    }
}
