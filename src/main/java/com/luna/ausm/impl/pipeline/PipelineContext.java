package com.luna.ausm.impl.pipeline;

import com.luna.ausm.api.pipeline.shader.ProgramStage;
import com.luna.ausm.api.pipeline.shader.WorldRenderingPhase;
import com.luna.ausm.impl.pipeline.render.TextureBinder;
import com.luna.ausm.impl.pipeline.vertex.ExtendedVertexFormats;
import com.luna.ausm.impl.pipeline.shader.ShaderProgram;
import net.minecraft.util.BlockRenderLayer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

public class PipelineContext extends PipelineDeferredPassOrchestration5 {
    /** Curvy Pipes supplies legacy arrays, not AUSM's extended terrain stride. */
    public void prepareCurvyPipesDraw() {
        if (!isPipelineActive || !worldFrameActive || renderingGuiScreen()) {
            return;
        }
        if (renderingShadowMap) {
            restorePassAfterDistantHorizons();
        } else {
            restoreActiveWorldPassAfterExternalShader();
        }
        PipelineGlState.disablePipelineVertexAttributes();
        // Disabled generic arrays retain their last constant values. Do not
        // classify pipes as the last terrain block or reuse its tangent.
        GL20.glVertexAttrib4f(ExtendedVertexFormats.MC_ENTITY_ATTRIBUTE, 0, 0, 0, 0);
        GL20.glVertexAttrib2f(ExtendedVertexFormats.MC_MID_TEX_COORD_ATTRIBUTE, 0, 0);
        GL20.glVertexAttrib4f(ExtendedVertexFormats.AT_TANGENT_ATTRIBUTE, 1, 0, 0, 1);
        GL20.glVertexAttrib4f(ExtendedVertexFormats.AT_MID_BLOCK_ATTRIBUTE, 0, 0, 0, 0);
        TextureBinder.restoreDefaultTextureUnit();
    }

    public boolean canCaptureDistantHorizonsFrame() {
        return isPipelineActive && worldFrameActive && !renderingShadowMap
                && !isBetterPortalsExternalWorldTarget() && pingPongManager.isInitialized();
    }

    /** Also restores the shadow pass when DH is called by vanilla's shadow fallback. */
    public void restorePassAfterDistantHorizons() {
        if (isPipelineActive && worldFrameActive && activePass != null
                && (activePass.stage() == ProgramStage.GBUFFERS || activePass.stage() == ProgramStage.SHADOW)) {
            if (renderingShadowMap) {
                shadowFramebuffer.bindForRendering();
            } else {
                bindWorldFramebuffer();
            }
            self().bindPass(activePass);
        }
    }

    /**
     * Public compatibility entrypoint for optional mods that resolve the
     * pipeline through reflection. Keep this method declared on the public
     * facade rather than relying on inheritance from a package-private part.
     */
    public static PipelineContext getInstance() {
        return INSTANCE;
    }

    /** Starts a detail timer for the shadered main-view solid-terrain draw route. */
    public int beginTerrainSolidGpuProbe(boolean indirect) {
        if (!isPipelineActive || renderingShadowMap || getPhase() != WorldRenderingPhase.TERRAIN_SOLID) {
            return -1;
        }
        return PipelineGpuTiming.begin(indirect
                ? PipelineGpuTiming.TERRAIN_SOLID_INDIRECT_DRAWS
                : PipelineGpuTiming.TERRAIN_SOLID_SCALAR_DRAWS);
    }

    public void endTerrainSolidGpuProbe(int token) {
        PipelineGpuTiming.end(token);
    }

    private boolean cutoutDepthEnabled = true;

    public void setCutoutDepthEnabled(boolean enabled) {
        cutoutDepthEnabled = enabled;
    }

    public int beginTerrainDepthTimer(BlockRenderLayer layer) {
        return switch (layer) {
            case SOLID -> PipelineGpuTiming.begin(PipelineGpuTiming.TERRAIN_SOLID_DEPTH);
            case CUTOUT_MIPPED -> PipelineGpuTiming.begin(PipelineGpuTiming.TERRAIN_CUTOUT_MIPPED_DEPTH);
            case CUTOUT -> PipelineGpuTiming.begin(PipelineGpuTiming.CUTOUT_DEPTH);
            default -> -1;
        };
    }

    public void endTerrainDepthTimer(int token) {
        PipelineGpuTiming.end(token);
    }

    public int terrainDepthUniform(BlockRenderLayer layer) {
        if (!isPipelineActive || !worldFrameActive || renderingShadowMap
                || isBetterPortalsExternalWorldTarget()
                || !GLContext.getCapabilities().OpenGL30) {
            return -1;
        }
        boolean matchesLayer = switch (layer) {
            case CUTOUT -> cutoutDepthEnabled && getPhase() == WorldRenderingPhase.TERRAIN_CUTOUT;
            case CUTOUT_MIPPED -> getPhase() == WorldRenderingPhase.TERRAIN_CUTOUT_MIPPED;
            case SOLID -> getPhase() == WorldRenderingPhase.TERRAIN_SOLID;
            default -> false;
        };
        if (!matchesLayer) {
            return -1;
        }
        ShaderProgram shader = activeProgram();
        if (shader == null || shader.isGeometric() || shader.isTessellated()) {
            return -1;
        }
        int location = shader.getUniformLocation("ausmAtlasAlphaDepthOnly");
        if (location < 0 && layer == BlockRenderLayer.CUTOUT) {
            location = shader.getUniformLocation("ausmCutoutDepthOnly");
        }
        if (location < 0 || shader.getId() != GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
                || !GL11.glIsEnabled(GL11.GL_DEPTH_TEST) || !GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
                || GL11.glGetInteger(GL11.GL_DEPTH_FUNC) != GL11.GL_LEQUAL
                || GL11.glIsEnabled(GL11.GL_STENCIL_TEST) || GL11.glIsEnabled(GL11.GL_COLOR_LOGIC_OP)) {
            return -1;
        }
        int outputs = effectiveDrawBuffersForCurrentPhase(effectivePipelineProgram(activePass)).size();
        for (int i = 0; i < outputs; i++) {
            if (GL30.glIsEnabledi(GL11.GL_BLEND, i)) {
                return -1;
            }
        }
        return location;
    }

    public void startGpuTraceCapture() {
        PipelineGpuTiming.startCapture();
    }

    public void stopGpuTraceCapture() {
        PipelineGpuTiming.stopCapture();
    }

    public boolean isGpuTraceCaptureRequested() {
        return PipelineGpuTiming.isCaptureRequested();
    }

    public String getLastGpuTraceSummary() {
        return PipelineGpuTiming.lastSummary();
    }

}
