package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.Set;

/** Streams a deterministic, strictly horizontal maze in a remote Overworld region. */
public final class MazeWorldGenerator {
    public static final int MAZE_FLOOR_Y = 80;
    // A remote region inside the legal Overworld build height and world border.
    public static final int MAZE_ORIGIN_X = 29_000_000;
    public static final int MAZE_ORIGIN_Z = 29_000_000;
    public static final int CELL_SIZE = 4;
    private static final Set<Long> GENERATED = new HashSet<>();

    private MazeWorldGenerator() {}

    public static void prepare(ServerLevel level, int centerX, int centerZ, int radius) {
        long seed = level.getSeed();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                long key = cellKey(seed, x, z);
                synchronized (GENERATED) {
                    if (!GENERATED.add(key)) continue;
                }
                generateCell(level, seed, x, z);
            }
        }
    }

    private static void generateCell(ServerLevel level, long seed, int cellX, int cellZ) {
        int startX = MAZE_ORIGIN_X + cellX * CELL_SIZE;
        int startZ = MAZE_ORIGIN_Z + cellZ * CELL_SIZE;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        // Clear the interior so existing Overworld terrain cannot obstruct
        // the maze. The roof encloses every passage and hides the sky.
        for (int x = 0; x < CELL_SIZE; x++) {
            for (int z = 0; z < CELL_SIZE; z++) {
                set(level, pos, startX + x, MAZE_FLOOR_Y, startZ + z, Blocks.POLISHED_ANDESITE);
                for (int h = 1; h <= 3; h++) {
                    set(level, pos, startX + x, MAZE_FLOOR_Y + h, startZ + z, Blocks.AIR);
                }
                set(level, pos, startX + x, MAZE_FLOOR_Y + 4, startZ + z, Blocks.BLACK_CONCRETE);
            }
        }

        // Only horizontal N/S/E/W connections are possible. Each opening is 2 wide.
        for (MazeTopology.Direction direction : MazeTopology.Direction.values()) {
            boolean open = MazeTopology.connected(seed, cellX, cellZ, direction);
            for (int offset = 0; offset < CELL_SIZE; offset++) {
                if (open && (offset == 1 || offset == 2)) continue;
                int x = switch (direction) {
                    case EAST -> startX + CELL_SIZE - 1;
                    case WEST -> startX;
                    default -> startX + offset;
                };
                int z = switch (direction) {
                    case SOUTH -> startZ + CELL_SIZE - 1;
                    case NORTH -> startZ;
                    default -> startZ + offset;
                };
                for (int h = 1; h <= 3; h++) {
                    set(level, pos, x, MAZE_FLOOR_Y + h, z, Blocks.YELLOW_CONCRETE);
                }
            }
        }
    }

    private static void set(ServerLevel level, BlockPos.Mutable pos, int x, int y, int z, Block block) {
        pos.set(x, y, z);
        if (!level.getBlockState(pos).is(block)) {
            level.setBlock(pos, block.defaultBlockState(), 3);
        }
    }

    private static long cellKey(long seed, int x, int z) {
        long value = seed ^ (long) x * 0x9E3779B97F4A7C15L
                ^ (long) z * 0xD1B54A32D192ED03L;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
