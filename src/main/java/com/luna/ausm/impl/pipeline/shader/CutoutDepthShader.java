package com.luna.ausm.impl.pipeline.shader;

/** Specialize the pack's own alpha/depth calculation, including material-specific discards. */
final class CutoutDepthShader {
    private CutoutDepthShader() { }

    static boolean supportsPack(String name) {
        return ShaderCompiler.PATCHED_EUPHORIA.equals(name)
                && Boolean.parseBoolean(System.getProperty("ausm.cutoutDepthPrepass", "true"));
    }

    static String transform(String source) {
        String main = "//Program//\nvoid main() {";
        String output = "    gl_FragData[0] = color;";
        int start = source.indexOf(main);
        int write = source.indexOf(output, start);
        if (start < 0 || write < 0 || !source.contains("AUSM_ENTREE_EMISSION")
                || source.contains("AUSM_TERRAIN_SHADER_PROBE")) {
            return source;
        }

        String body = source.substring(start + main.length(), write);
        String atlasDiscard = "if (color.a <= 0.00001) discard;";
        int discard = body.indexOf(atlasDiscard);
        String coverageOptions = "";
        if (discard >= 0 && discard == body.lastIndexOf(atlasDiscard)) {
            coverageOptions = """
                    #if defined IPBR && IPBR_EMISSIVE_MODE == 1 && SEASONS == 0
                    #if !defined SNOWY_WORLD && !defined MOSS_NOISE_INTERNAL && !defined SAND_NOISE_INTERNAL
                    #if !defined DH_BLENDING && !defined GBUFFERS_COLORWHEEL && !defined COLOR_CODED_PROGRAMS
                    #define AUSM_ATLAS_ALPHA_COVERAGE
                    #endif
                    #endif
                    #endif
                    """;
            // Unmapped blocks and this pack's first foliage group retain atlas alpha.
            // Other materials can resample alpha or discard later, including distant snow.
            String earlyCoverage = """

                    #ifdef AUSM_ATLAS_ALPHA_COVERAGE
                        if (depthOnly && (mat == 0 || (mat >= 10000 && mat < 10024))) {
                            gl_FragData[0] = vec4(0.0, 0.0, 0.0, color.a);
                            return;
                        }
                    #endif
                    """;
            int insert = discard + atlasDiscard.length();
            body = body.substring(0, insert) + earlyCoverage + body.substring(insert);
        }

        // The linked uniform identifies which variant is safe to use for the additional layers.
        // Both draws share the vertex stage, so animated positions match for GL_EQUAL.
        String entry = """
                //Program//
                #if defined OVERWORLD && !defined POM && !defined PHOTONICS_LIGHTING && !defined GBUFFERS_VOXELS
                #define AUSM_CUTOUT_DEPTH_VARIANT
                %s#ifdef AUSM_ATLAS_ALPHA_COVERAGE
                uniform bool ausmAtlasAlphaDepthOnly;
                #define AUSM_DEPTH_ONLY ausmAtlasAlphaDepthOnly
                #else
                uniform bool ausmCutoutDepthOnly;
                #define AUSM_DEPTH_ONLY ausmCutoutDepthOnly
                #endif
                void ausmTerrainFragment(bool depthOnly);
                void main() {
                    if (AUSM_DEPTH_ONLY) ausmTerrainFragment(true);
                    else ausmTerrainFragment(false);
                }
                void ausmTerrainFragment(bool depthOnly) {
                #else
                void main() {
                #endif
                """.formatted(coverageOptions);
        String alpha = """
                    #ifdef AUSM_CUTOUT_DEPTH_VARIANT
                    if (depthOnly) {
                        gl_FragData[0] = vec4(0.0, 0.0, 0.0, color.a);
                        return;
                    }
                    #endif
                """;
        return source.substring(0, start) + entry + body + alpha + source.substring(write);
    }
}
