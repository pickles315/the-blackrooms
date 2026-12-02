package com.pickles315.blackrooms;

import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

/**
 * First-pass Backrooms room generator.
 *
 * Each loaded Overworld chunk receives a deterministic stone room above the
 * normal terrain. Neighboring chunks calculate their shared doorway from the
 * same world-coordinate hash, so openings line up on both sides of a border.
 */
public final class RoomWorldGenerator {
    public static final int ROOM_FLOOR_Y = 320;
    private static final int WALL_HEIGHT = 4;
    private static final int DOOR_WIDTH = 2;
    private static final int DOOR_HEIGHT = 2;

    private RoomWorldGenerator() {
    }

    public static void generate(ServerWorld world, WorldChunk chunk) {
        if (world.getRegistryKey() != net.minecraft.world.World.OVERWORLD) {
            return;
        }

        int startX = chunk.getPos().getStartX();
        int startZ = chunk.getPos().getStartZ();
        long seed = world.getSeed();

        // A solid stone floor fills the room footprint.
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                set(world, startX + x, ROOM_FLOOR_Y, startZ + z, Blocks.STONE);
            }
        }

        // Four-block-high perimeter walls, with matching 2x2 openings.
        for (int offset = 0; offset < 16; offset++) {
            buildWallColumn(world, seed, startX, startZ, offset, true, false);
            buildWallColumn(world, seed, startX, startZ, offset, true, true);
            buildWallColumn(world, seed, startX, startZ, offset, false, false);
            buildWallColumn(world, seed, startX, startZ, offset, false, true);
        }
    }

    private static void buildWallColumn(ServerWorld world, long seed, int startX,
                                        int startZ, int offset, boolean northSouth,
                                        boolean farSide) {
        int x = northSouth
                ? startX + offset
                : startX + (farSide ? 15 : 0);
        int z = northSouth
                ? startZ + (farSide ? 15 : 0)
                : startZ + offset;

        boolean doorway = isDoorway(seed, startX, startZ, northSouth, farSide)
                && offset >= 7 && offset < 7 + DOOR_WIDTH;

        for (int height = 1; height <= WALL_HEIGHT; height++) {
            if (doorway && height <= DOOR_HEIGHT) {
                continue;
            }
            set(world, x, ROOM_FLOOR_Y + height, z, Blocks.STONE);
        }
    }

    /**
     * The hash uses the shared border's world coordinate, not the individual
     * chunk, ensuring both adjacent chunks agree about whether a door exists.
     */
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

    private static void set(ServerWorld world, int x, int y, int z,
                            net.minecraft.block.Block block) {
        world.setBlockState(new BlockPos(x, y, z), block.getDefaultState(), 3);
    }
}
