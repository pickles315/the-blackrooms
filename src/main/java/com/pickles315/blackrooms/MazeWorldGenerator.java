package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.Set;

/**
 * Generates the portal maze as actual Overworld geometry below Level 0.
 * Because the tunnel is real chunk geometry, Minecraft's normal perspective,
 * depth testing, fog and lighting show it through the floor opening without
 * a second camera or a backend-specific framebuffer.
 */
public final class MazeWorldGenerator {
    public static final int MAZE_FLOOR_Y = 310;
    public static final int CELL_SIZE = 4;
    private static final int MAZE_CEILING_Y = MAZE_FLOOR_Y + 4;
    private static final Set<Long> GENERATED = new HashSet<>();
    private static final Set<Long> PORTAL_SHAFTS = new HashSet<>();

    private MazeWorldGenerator() {}

    /** Stream a square of maze cells around the player's current cell. */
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

    /**
     * Builds the 2x2 vertical drop shaft and opens its bottom into the maze.
     * The maze starts directly beneath the portal's exact world coordinates.
     */
    public static void preparePortal(ServerLevel level, int chunkX, int chunkZ) {
        int portalX = chunkX * 16 + MazePortalPlacement.LOCAL_MIN;
        int portalZ = chunkZ * 16 + MazePortalPlacement.LOCAL_MIN;
        int centerCellX = Math.floorDiv(portalX + 1, CELL_SIZE);
        int centerCellZ = Math.floorDiv(portalZ + 1, CELL_SIZE);

        prepare(level, centerCellX, centerCellZ, 4);

        long portalKey = level.getSeed() ^ ChunkPos.pack(chunkX, chunkZ)
                ^ 0x6A09E667F3BCC909L;
        synchronized (PORTAL_SHAFTS) {
            if (!PORTAL_SHAFTS.add(portalKey)) return;
        }

        // Clear the 2x2 shaft from immediately under the Level 0 floor
        // down to the maze ceiling. Four solid sides make it read as depth.
        for (int y = MAZE_CEILING_Y + 1; y < RoomWorldGenerator.ROOM_FLOOR_Y; y++) {
            for (int offset = 0; offset < MazePortalPlacement.SIZE; offset++) {
                set(level, portalX + offset, y, portalZ, Blocks.AIR);
                set(level, portalX + offset, y, portalZ + 1, Blocks.AIR);
                set(level, portalX, y, portalZ + offset, Blocks.AIR);
                set(level, portalX + 1, y, portalZ + offset, Blocks.AIR);

                // Keep the shaft walls only at its upper two layers.
                // At the bottom the entry turns into the horizontal maze,
                // so the main maze never has a direct line of sight to sky.
                if (y >= RoomWorldGenerator.ROOM_FLOOR_Y - 2) {
                    set(level, portalX - 1, y, portalZ + offset, Blocks.STONE);
                    set(level, portalX + 2, y, portalZ + offset, Blocks.STONE);
                    set(level, portalX + offset, y, portalZ - 1, Blocks.STONE);
                    set(level, portalX + offset, y, portalZ + 2, Blocks.STONE);
                }
            }
        }

        // Open only the 2x2 ceiling entrance. The passage immediately bends
        // east and then north, hiding the shaft from the maze's sight lines.
        for (int x = 0; x < MazePortalPlacement.SIZE; x++) {
            for (int z = 0; z < MazePortalPlacement.SIZE; z++) {
                set(level, portalX + x, MAZE_CEILING_Y, portalZ + z, Blocks.AIR);
                for (int h = 1; h <= 3; h++) {
                    set(level, portalX + x, MAZE_FLOOR_Y + h, portalZ + z, Blocks.AIR);
                }
            }
        }

        // Straight leg of the 2-wide, 3-high entry passage.
        for (int x = 2; x <= 5; x++) {
            for (int z = 0; z < MazePortalPlacement.SIZE; z++) {
                for (int h = 1; h <= 3; h++) {
                    set(level, portalX + x, MAZE_FLOOR_Y + h, portalZ + z, Blocks.AIR);
                }
            }
        }

        // 90-degree bend into the horizontal maze. Its roof remains solid,
        // so looking up from the maze shows darkness rather than the sky.
        for (int z = -4; z <= -1; z++) {
            for (int x = 4; x <= 5; x++) {
                for (int h = 1; h <= 3; h++) {
                    set(level, portalX + x, MAZE_FLOOR_Y + h, portalZ + z, Blocks.AIR);
                }
            }
        }

        // Give both legs proper side walls so the entrance is a real L-shaped
        // tunnel rather than an open room with a hole in its ceiling.
        for (int x = 2; x <= 3; x++) {
            for (int h = 1; h <= 3; h++) {
                set(level, portalX + x, MAZE_FLOOR_Y + h, portalZ - 1, Blocks.STONE);
                set(level, portalX + x, MAZE_FLOOR_Y + h, portalZ + 2, Blocks.STONE);
            }
        }
        for (int z = -4; z <= -1; z++) {
            for (int h = 1; h <= 3; h++) {
                set(level, portalX + 3, MAZE_FLOOR_Y + h, portalZ + z, Blocks.STONE);
                set(level, portalX + 6, MAZE_FLOOR_Y + h, portalZ + z, Blocks.STONE);
            }
        }
    }

    private static void generateCell(ServerLevel level, long seed, int cellX, int cellZ) {
        int startX = cellX * CELL_SIZE;
        int startZ = cellZ * CELL_SIZE;
        // Three-block-tall walkable tunnel, with a solid floor and dark roof.
        for (int x = 0; x < CELL_SIZE; x++) {
            for (int z = 0; z < CELL_SIZE; z++) {
                set(level, startX + x, MAZE_FLOOR_Y, startZ + z, Blocks.POLISHED_ANDESITE);
                for (int h = 1; h <= 3; h++) {
                    set(level, startX + x, MAZE_FLOOR_Y + h, startZ + z, Blocks.AIR);
                }
                set(level, startX + x, MAZE_CEILING_Y, startZ + z, Blocks.STONE);
            }
        }

        // Shared deterministic edges guarantee that neighboring cells agree.
        // Only N/S/E/W openings are generated; there are no vertical branches.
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
                    set(level, x, MAZE_FLOOR_Y + h, z, Blocks.POLISHED_ANDESITE);
                }
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.Block block) {
        BlockPos pos = new BlockPos(x, y, z);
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
