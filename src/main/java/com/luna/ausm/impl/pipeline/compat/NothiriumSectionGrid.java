package com.luna.ausm.impl.pipeline.compat;

/**
 * Finds the slots of Nothirium's section array that can hold sections near the
 * camera, so a short shadow distance does not pay for the whole render distance.
 * <p>
 * The array is a wrapping grid: on each axis a section sits in the slot given by
 * its section coordinate modulo the grid size, wherever the camera is. A range
 * of sections no wider than the grid therefore maps to distinct slots. A slot may
 * still hold a section from outside the range, so callers must keep testing the
 * position of every section they get back.
 */
final class NothiriumSectionGrid {
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final int[] slotsX;
    private final int[] slotsY;
    private final int[] slotsZ;
    private int[] indices = new int[0];

    NothiriumSectionGrid(int sizeX, int sizeY, int sizeZ) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        slotsX = new int[sizeX];
        slotsY = new int[sizeY];
        slotsZ = new int[sizeZ];
    }

    /** Whether the section at this block position belongs in this slot of the array. */
    boolean holds(int index, int blockX, int blockY, int blockZ) {
        return index == index(Math.floorMod(blockX >> 4, sizeX),
                Math.floorMod(blockY >> 4, sizeY),
                Math.floorMod(blockZ >> 4, sizeZ));
    }

    /**
     * Collects, in array order, every slot that can hold a section inside the
     * world whose center is within {@code distance} blocks of the camera.
     *
     * @return the number of slots, to be read with {@link #slot(int)}
     */
    int findNear(double cameraX, double cameraY, double cameraZ, double distance, int worldHeight) {
        int countX = fillSlots(slotsX, firstSection(cameraX, distance), lastSection(cameraX, distance));
        int countY = fillSlots(slotsY, Math.max(0, firstSection(cameraY, distance)),
                Math.min((worldHeight - 1) >> 4, lastSection(cameraY, distance)));
        int countZ = fillSlots(slotsZ, firstSection(cameraZ, distance), lastSection(cameraZ, distance));
        int total = countX * countY * countZ;
        if (indices.length < total) {
            indices = new int[total];
        }
        int count = 0;
        for (int z = 0; z < countZ; z++) {
            for (int y = 0; y < countY; y++) {
                int row = index(0, slotsY[y], slotsZ[z]);
                for (int x = 0; x < countX; x++) {
                    indices[count++] = row + slotsX[x];
                }
            }
        }
        return count;
    }

    int slot(int position) {
        return indices[position];
    }

    private int index(int slotX, int slotY, int slotZ) {
        return (slotZ * sizeY + slotY) * sizeX + slotX;
    }

    // Both ends round outwards; the caller's own distance test decides the edge.
    private static int firstSection(double camera, double distance) {
        return (int) Math.floor((camera - distance - 8.0D) / 16.0D);
    }

    private static int lastSection(double camera, double distance) {
        return (int) Math.ceil((camera + distance - 8.0D) / 16.0D);
    }

    /** Writes the slots of sections first..last in ascending order, each at most once. */
    private static int fillSlots(int[] slots, int first, int last) {
        int size = slots.length;
        long width = Math.min(size, (long) last - first + 1L);
        if (width <= 0L) {
            return 0;
        }
        int start = Math.floorMod(first, size);
        int wrapped = (int) Math.max(0L, start + width - size);
        int count = 0;
        for (int slot = 0; slot < wrapped; slot++) {
            slots[count++] = slot;
        }
        for (int slot = start; count < width; slot++) {
            slots[count++] = slot;
        }
        return count;
    }
}
