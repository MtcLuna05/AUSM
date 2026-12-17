package com.luna.ausm.impl.pipeline.shader;

/** Feed native DH coverage and view-space distance to Euphoria's deferred atmosphere. */
final class EuphoriaNativeLodFog {
    private EuphoriaNativeLodFog() { }

    static String transform(String source) {
        String stage = "#define DEFERRED1\n";
        int header = source.indexOf(stage);
        String skyEnd = "    #if defined NETHER && NETHER_NOISE == 1\n        netherNoise = GetNetherNoise";
        String border = "float fog = lPos / renderDistance;";
        if (header < 0 || !source.contains(skyEnd) || !source.contains(border)
                || !source.contains("DoFog(color, skyFade, lViewPos, playerPos, VdotU, VdotS, dither, false, 0.0);")) {
            return source;
        }
        String uniforms = """
                uniform sampler2D ausmLodColor;
                uniform sampler2D ausmLodDepth;
                uniform mat4 ausmLodInverse;
                uniform float ausmLodEmptyDepth;
                uniform float ausmLodRadius;
                """;
        String fog = """
                if (ausmLodRadius > 0.0 && z0 == 1.0) {
                    float depth = texture2D(ausmLodDepth, texCoord).r;
                    if (abs(depth - ausmLodEmptyDepth) > 0.0000001) {
                        vec4 lod = texture2D(ausmLodColor, texCoord);
                        vec4 view = ausmLodInverse * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
                        if (view.w > 0.0 && lod.a > 0.0001) {
                            viewPos = vec4(view.xyz / view.w, 1.0);
                            lViewPos = length(viewPos.xyz);
                            playerPos = ViewToPlayer(viewPos.xyz);
                            float coverage = lod.a;
                            float lodSkyFade = 0.0;
                            waterRefColor = mix(waterRefColor, lod.rgb, coverage);
                            DoFog(lod, lodSkyFade, lViewPos, playerPos, VdotU, VdotS, dither, false, 0.0);
                            color = mix(color, lod, coverage);
                            skyFade = mix(skyFade, lodSkyFade, coverage);
                        }
                    }
                }

                """;
        // Move the border of the visible world to the LOD radius for both sides of the handoff.
        // Atmospheric fog retains the same pack settings and weather inputs as nearby terrain.
        int insert = header + stage.length();
        source = source.substring(0, insert) + uniforms + source.substring(insert);
        return source
                .replace(border, "float fog = lPos / (ausmLodRadius > 0.0 ? ausmLodRadius : renderDistance);")
                .replace(skyEnd, fog + skyEnd);
    }
}
