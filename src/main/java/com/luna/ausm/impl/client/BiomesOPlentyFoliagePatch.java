package com.luna.ausm.impl.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Use each shader family's own wind and shadow materials for the paged 1.12 blocks. */
final class BiomesOPlentyFoliagePatch {
    private static final String GRASSES = """
            biomesoplenty:plant_0:variant=shortgrass biomesoplenty:plant_0:variant=mediumgrass
            biomesoplenty:plant_0:variant=wheatgrass biomesoplenty:plant_0:variant=dampgrass
            biomesoplenty:plant_0:variant=deadgrass biomesoplenty:plant_0:variant=desertgrass
            biomesoplenty:plant_0:variant=koru biomesoplenty:plant_1:variant=dunegrass
            biomesoplenty:plant_1:variant=spectralfern biomesoplenty:plant_1:variant=wildrice
            biomesoplenty:plant_1:variant=cattail biomesoplenty:plant_1:variant=rivercane
            biomesoplenty:plant_1:variant=reed biomesoplenty:plant_1:variant=barley
            """.strip().replace('\n', ' ');
    private static final String LEAVES = """
            biomesoplenty:leaves_0 biomesoplenty:leaves_1 biomesoplenty:leaves_2 biomesoplenty:leaves_3
            biomesoplenty:leaves_4 biomesoplenty:leaves_5 biomesoplenty:leaves_6
            """.strip().replace('\n', ' ');

    private BiomesOPlentyFoliagePatch() { }

    static void apply(Path properties, int grass, int lower, int upper, int leaves) throws IOException {
        if (!Files.isRegularFile(properties)) return;
        List<String> lines = Files.readAllLines(properties);
        boolean changed = EuphoriaEntreePackGenerator.mergeBlockMappingValues(lines, grass, GRASSES);
        changed |= EuphoriaEntreePackGenerator.mergeBlockMappingValues(lines, lower, "biomesoplenty:double_plant:half=lower");
        changed |= EuphoriaEntreePackGenerator.mergeBlockMappingValues(lines, upper, "biomesoplenty:double_plant:half=upper");
        changed |= EuphoriaEntreePackGenerator.mergeBlockMappingValues(lines, leaves, LEAVES);
        if (changed) Files.write(properties, lines);
    }
}
