package com.luna.ausm.impl.pipeline.compat;

import com.luna.ausm.api.pipeline.shader.WorldRenderingPhase;
import com.luna.ausm.impl.pipeline.PipelineContext;

/** Binds the beacon-beam phase around Actually Additions laser geometry. */
public final class ActuallyAdditionsLaserCompat {
    private ActuallyAdditionsLaserCompat() {
    }

    public static void begin() {
        PipelineContext context = PipelineContext.getInstance();
        context.beginPhase(WorldRenderingPhase.BEACON_BEAM);
        context.prepareUntexturedEmissiveWorldRenderState();
    }

    public static void end() {
        PipelineContext context = PipelineContext.getInstance();
        context.endPass();
        context.finishExternalWorldOverlayRender("Actually Additions laser");
    }
}
