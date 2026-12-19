package com.luna.ausm.impl.mixin.pipeline;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.luna.ausm.impl.pipeline.PipelineContext;
import java.util.Set;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderGlobal.class)
public abstract class ShaderTerrainRebuildMixin {
    // Use Forge's normal pending queue for shadow casters, including sections
    // outside the main camera. The main camera still prioritizes nearby edits.
    @ModifyExpressionValue(method = "func_174970_a",
            at = @At(value = "FIELD", target = "Lnet/minecraftforge/common/ForgeModContainer;alwaysSetupTerrainOffThread:Z"),
            remap = false, require = 0)
    private boolean ausm$queueShadowChunkRebuilds(boolean configured) {
        return configured || PipelineContext.getInstance().isShadowPassActive();
    }

    // setupTerrain merges the old pending set into the new one after its loop.
    // Retire a completed immediate rebuild before that merge can enqueue it again.
    @WrapOperation(method = "func_174970_a",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/ChunkRenderDispatcher;func_178505_b(Lnet/minecraft/client/renderer/chunk/RenderChunk;)Z"),
            remap = false, require = 0)
    private boolean ausm$retireCompletedChunk(ChunkRenderDispatcher dispatcher, RenderChunk chunk,
                                               Operation<Boolean> build, @Local Set<RenderChunk> previousQueue) {
        boolean completed = build.call(dispatcher, chunk);
        if (completed && PipelineContext.getInstance().isPipelineActive()) {
            previousQueue.remove(chunk);
        }
        return completed;
    }
}
