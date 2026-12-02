package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * First-pass deterministic room generator for the space above the Overworld.
 * Neighboring chunks derive matching door openings from their shared border.
 */
public final class RoomWorldGenerator {
    public static final int ROOM_FLOOR_Y = 320;
    private static final int WALL_HEIGHT = 4;
    private static final int DOOR_WIDTH = 2;
    private static final int DOOR_HEIGHT = 2;

    private RoomWorldGenerator() {
    }

    /** Builds a lightweight placement plan; actual block changes are spread across ticks. */
    public static List<BlockPos> createPlan(ServerLevel level, LevelChunk chunk) {
        List<BlockPos> positions = new ArrayList<>();
        if (level.dimension() != Level.OVERWORLD) {
            return positions;
        }

        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        long seed = level.getSeed();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                positions.add(new BlockPos(startX + x, ROOM_FLOOR_Y, startZ + z));
            }
        }

        for (int offset = 0; offset < 16; offset++) {
            addWallColumn(positions, seed, startX, startZ, offset, true, false);
            addWallColumn(positions, seed, startX, startZ, offset, true, true);
            addWallColumn(positions, seed, startX, startZ, offset, false, false);
            addWallColumn(positions, seed, startX, startZ, offset, false, true);
        }
        return positions;
    }

    private static void addWallColumn(List<BlockPos> positions, long seed, int startX,
                                      int startZ, int offset, boolean northSouth,
                                      boolean farSide) {
        int x = northSouth ? startX + offset : startX + (farSide ? 15 : 0);
        int z = northSouth ? startZ + (farSide ? 15 : 0) : startZ + offset;

        boolean doorway = isDoorway(seed, startX, startZ, northSouth, farSide)
                && offset >= 7 && offset < 7 + DOOR_WIDTH;

        for (int height = 1; height <= WALL_HEIGHT; height++) {
            if (doorway && height <= DOOR_HEIGHT) {
                continue;
            }
            positions.add(new BlockPos(x, ROOM_FLOOR_Y + height, z));
        }
    }

    public static void placeBlock(ServerLevel level, BlockPos pos) {
        // Flag 2 updates clients without triggering unnecessary neighbor physics.
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
    }

    private static boolean isDoorway(long seed, int startX, int startZ,
                                     boolean northSouth, boolean farSide) {
        long borderX = northSouth ? startX : startX + (farSide ? 16 : 0);
        long borderZ = northSouth ? startZ + (farSide ? 16 : 0) : startZ;
        long orientation = northSouth ? 0x4F1BBCDCBFA54001L : 0x369DEA0F31A53F85L;
        long value = mix(seed ^ borderX * 341873128712L
                ^ borderZ * 132897987541L ^ orientation);
        return Math.floorMod(value, 100) < 68;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
