package com.luna.ausm.impl.client;

import com.google.common.hash.Hashing;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Complementary Unbound/Reimagined and Euphoria connection points. */
final class ComplementaryShaderPackAdapter implements ShaderPackFamilyAdapter {
    static final ComplementaryShaderPackAdapter INSTANCE = new ComplementaryShaderPackAdapter();

    private ComplementaryShaderPackAdapter() {
    }

    @Override
    public String familyId() {
        return "complementary";
    }

    @Override
    public boolean supportsSource(String sourcePackName) {
        return sourcePackName != null
                && (sourcePackName.startsWith("ComplementaryUnbound")
                || sourcePackName.startsWith("ComplementaryReimagined")
                || sourcePackName.startsWith("Complimentary Entree + EuphoriaPatches_"));
    }

    @Override
    public boolean recognizes(ShaderPackPatchContext context) throws IOException {
        if (!context.hasShader("program/gbuffers_terrain.glsl")
                || !context.hasShader("program/gbuffers_skytextured.glsl")) {
            return false;
        }
        String terrain = Files.readString(context.shader("program/gbuffers_terrain.glsl"));
        return terrain.contains("Complementary Shaders by EminGT");
    }

    @Override
    public void applyVisualPatches(ShaderPackPatchContext context) throws IOException {
        BiomesOPlentyFoliagePatch.apply(context.shader("block.properties"), 10005, 10005, 10021, 10009);
        BiomesOPlentyFoliagePatch.apply(context.shader("blockProperties/1.8+/block.properties"), 10005, 10005, 10021, 10009);
        EuphoriaEntreePackGenerator.installBundledLuminousBlockMappings(context.packRoot());
        EuphoriaEntreePackGenerator.ensureAUSMOptionsCategory(
                context.shader("shaders.properties"), context.shader("lang/en_US.lang"));
        AstralConstellationPatch.inject(context.packRoot());
        EntreeCompatibilityPatches.inject(context.packRoot());
        EuphoriaEntreePackGenerator.installBundledLegacyBlockMappings(context.packRoot());
        ComplementaryGlintPatch.inject(context.packRoot(), context.sourcePackName());
    }

    @Override
    public void applyOptimizationPatches(ShaderPackPatchContext context) throws IOException {
        EuphoriaEntreePackGenerator.ensureLodApiDeclaration(context.shader("shaders.properties"));
        EuphoriaEntreePackGenerator.ensureBundledLodHelper(context.shader("lib/ausm/distantLod.glsl"));
        EuphoriaEntreePackGenerator.ensureStablePixelationLibrary(context.shader("lib/misc/pixelation.glsl"));
        optimizeTaaEdgeSampling(context.shader("lib/antialiasing/taa.glsl"));
        EuphoriaEntreePackGenerator.ensureDriverSafeFxaaLibrary(context.shader("lib/antialiasing/fxaa.glsl"));
        EuphoriaEntreePackGenerator.ensureClampedVolumetricLight(
                context.shader("lib/atmospherics/volumetricLight/volumetricLight.glsl"));
        EuphoriaEntreeLodPatches.inject(context.packRoot());
        EuphoriaEntreePackGenerator.injectLodHelperIntoProgram(context.shader("program/gbuffers_terrain.glsl"));
        EuphoriaEntreePackGenerator.injectLodHelperIntoProgram(context.shader("program/gbuffers_water.glsl"));
    }

    private static void optimizeTaaEdgeSampling(Path library) throws IOException {
        if (!Files.isRegularFile(library)) {
            return;
        }
        String source = Files.readString(library);
        if (source.contains("// AUSM stationary TAA")) {
            return;
        }
        String normalized = source.replace("\r\n", "\n");
        // In this r5.10 library the only contribution of edge to the output is
        // scaled by camera translation. Other pack revisions may use it differently.
        if (!Hashing.sha256().hashString(normalized, StandardCharsets.UTF_8).toString().equals(
                "16673fe3ec5aae01a966b36f644b4c2c81b8826055812d379081c7430890dd3e")) {
            return;
        }
        String loop = "    for (int i = 0; i < 8; i++) {";
        String stationaryPath = """
                    // AUSM stationary TAA
                    if (all(equal(cameraPosition, previousCameraPosition))) {
                        for (int i = 0; i < 8; i++) {
                            vec3 clr = texelFetch(colortex3, texelCoordM1 + neighbourhoodOffsets[i], 0).rgb;
                            minclr = min(minclr, clr);
                            maxclr = max(maxclr, clr);
                        }
                        tempColor = ClipAABB(tempColor, minclr, maxclr);
                        return;
                    }
                """;
        String patched = normalized.replace(loop, stationaryPath + loop);
        Files.writeString(library, source.contains("\r\n") ? patched.replace("\n", "\r\n") : patched);
    }
}
