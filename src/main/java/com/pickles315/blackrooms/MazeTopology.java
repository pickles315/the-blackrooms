package com.pickles315.blackrooms;

/**
 * Infinite, deterministic, strictly horizontal maze topology.
 *
 * Cells connect only NORTH/SOUTH/EAST/WEST. A deterministic parent edge
 * connects every cell to the origin; extra deterministic edges add loops.
 * Leaves in the spanning tree naturally create dead ends.
 */
public final class MazeTopology {
    public enum Direction {
        NORTH(0, -1),
        SOUTH(0, 1),
        EAST(1, 0),
        WEST(-1, 0);

        public final int dx;
        public final int dz;

        Direction(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        public Direction opposite() {
            return switch (this) {
                case NORTH -> SOUTH;
                case SOUTH -> NORTH;
                case EAST -> WEST;
                case WEST -> EAST;
            };
        }
    }

    private static final int EXTRA_CONNECTION_PERCENT = 14;

    private MazeTopology() {}

    public static boolean connected(long seed, int cellX, int cellZ,
                                    Direction direction) {
        int nextX = cellX + direction.dx;
        int nextZ = cellZ + direction.dz;

        if (parentDirection(cellX, cellZ) == direction) return true;
        if (parentDirection(nextX, nextZ) == direction.opposite()) return true;

        // Hash the shared edge canonically so both adjacent cells agree.
        long edge;
        if (direction == Direction.EAST || direction == Direction.WEST) {
            int edgeX = Math.min(cellX, nextX);
            edge = seed ^ (long) edgeX * 0x9E3779B97F4A7C15L
                    ^ (long) cellZ * 0xD1B54A32D192ED03L
                    ^ 0xA24BAED4963EE407L;
        } else {
            int edgeZ = Math.min(cellZ, nextZ);
            edge = seed ^ (long) cellX * 0x9E3779B97F4A7C15L
                    ^ (long) edgeZ * 0xD1B54A32D192ED03L
                    ^ 0x369DEA0F31A53F85L;
        }
        return Math.floorMod(mix(edge), 100) < EXTRA_CONNECTION_PERCENT;
    }

    /**
     * Gives every non-origin cell one route closer to (0,0), forming a
     * connected spanning tree without any vertical or diagonal passages.
     */
    private static Direction parentDirection(int x, int z) {
        if (x > 0) return Direction.WEST;
        if (x < 0) return Direction.EAST;
        if (z > 0) return Direction.NORTH;
        if (z < 0) return Direction.SOUTH;
        return null;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
