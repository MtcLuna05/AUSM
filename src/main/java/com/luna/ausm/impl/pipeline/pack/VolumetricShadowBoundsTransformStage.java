package com.luna.ausm.impl.pipeline.pack;

import com.luna.ausm.api.pipeline.shader.RenderPass;

/** Keep Complementary's raw shadow fetches within the texture actually bound. */
final class VolumetricShadowBoundsTransformStage implements ShaderTransformStage {
    @Override
    public String apply(String source, ShaderTransformParameters parameters) {
        if (!parameters.fragmentShader() || parameters.pass() != RenderPass.COMPOSITE1
                || !source.contains("GetVolumetricLight") || !source.contains("shadowMapResolutionM")) {
            return source;
        }

        // The neutral shadow map is 1x1, while the pack's configured resolution
        // can still describe a much larger map. texelFetch does not clamp its
        // coordinates, so using that configured size can return undefined depth.
        return source.replace("vec2 shadowMapResolutionM = vec2(shadowMapResolution);",
                        "vec2 shadowMapResolutionM = vec2(textureSize(shadowtex0, 0)); // AUSM actual bound size")
                .replace("texelFetch(shadowtex0, ivec2(shadowPos.xy * shadowMapResolutionM), 0)",
                        "texelFetch(shadowtex0, clamp(ivec2(shadowPos.xy * shadowMapResolutionM), ivec2(0), textureSize(shadowtex0, 0) - ivec2(1)), 0)")
                .replace("texelFetch(shadowtex0, icoord, 0)",
                        "texelFetch(shadowtex0, clamp(icoord, ivec2(0), textureSize(shadowtex0, 0) - ivec2(1)), 0)");
    }
}
