package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Deterministic room generation for the space above the Overworld.
 * Large region cells choose a generation style, while smaller density cells
 * create clustered "veins" instead of isolated, evenly scattered rooms.
 */
public final class RoomWorldGenerator {
    public static final int ROOM_FLOOR_Y = 320;
    public static final int ROOM_ROOF_Y = ROOM_FLOOR_Y + 5;
    private static final int HIGH_ROOM_ROOF_Y = ROOM_FLOOR_Y + 9;
    private static final int WALL_HEIGHT = 4;
    private static final int HIGH_WALL_HEIGHT = 8;
    private static final int MAX_GENERATED_LAYER = 9;
    private static final int DOOR_WIDTH = 2;
    private static final int DOOR_HEIGHT = 2;
    private static final int REGION_CELL_SIZE = 12;
    private static final int CLUSTER_SIZE = 4;

    private enum RoomBiome {
        CUBICLES(0.94, 0.90, 0.82, 0.12),
        GRAVEYARD(0.30, 0.24, 0.18, 0.05),
        THE_HALLS(0.82, 0.76, 0.68, 0.10),
        MAZE(0.99, 0.96, 0.92, 0.08),
        DENSE_MAZE(1.0, 1.0, 1.0, 0.02),
        HIGH_CEILINGS(0.82, 0.76, 0.68, 0.10),
        PILLARS(0.0, 0.0, 0.0, 0.0);

        final double wallChance;
        final double extensionChance;
        final double extraWallChance;
        final double doorwayChance;

        RoomBiome(double wallChance, double extensionChance,
                  double extraWallChance, double doorwayChance) {
            this.wallChance = wallChance;
            this.extensionChance = extensionChance;
            this.extraWallChance = extraWallChance;
            this.doorwayChance = doorwayChance;
        }
    }

    private RoomWorldGenerator() {
    }

    /** Returns the deterministic ceiling height for the room style in a chunk. */
    public static int getRoofY(long seed, int chunkX, int chunkZ) {
        return biomeAt(seed, chunkX, chunkZ) == RoomBiome.HIGH_CEILINGS
                ? HIGH_ROOM_ROOF_Y : ROOM_ROOF_Y;
    }

    /** Creates a deterministic block placement plan; placement is spread across server ticks. */
    public static List<BlockPos> createPlan(long seed, int chunkX, int chunkZ) {
        BitSet positions = new BitSet((MAX_GENERATED_LAYER + 1) * 16 * 16);
        int startX = chunkX * 16;
        int startZ = chunkZ * 16;

        RoomBiome biome = biomeAt(seed, chunkX, chunkZ);
        double cluster = clusterStrength(seed, chunkX, chunkZ);
        int wallHeight = biome == RoomBiome.HIGH_CEILINGS ? HIGH_WALL_HEIGHT : WALL_HEIGHT;
        int roofY = biome == RoomBiome.HIGH_CEILINGS ? HIGH_ROOM_ROOF_Y : ROOM_ROOF_Y;
        
        // Keep a deterministic 2x2 aperture in rare portal chunks.
        // The portal block is inserted later by placeBlock; omitting these
        // positions here prevents the normal Backrooms floor from covering it.
        boolean portalChunk = MazePortalPlacement.hasPortal(seed, chunkX, chunkZ);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                // Include the aperture positions in the plan: placeBlock swaps
                // these four floor blocks for the invisible portal markers.
                mark(positions, startX, startZ, startX + x, ROOM_FLOOR_Y, startZ + z);
            }
        }

        // The stone-looking custom block uses glass-like lighting and
        // client-side visibility controlled by the player's height.
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                mark(positions, startX, startZ, startX + x, roofY, startZ + z);
            }
        }

        // Seal the vertical step where this chunk meets a neighboring
        // chunk with a different ceiling height. Without these risers,
        // players can climb into the space above the lower ceiling and escape.
        addCeilingRiser(positions, startX, startZ, seed, chunkX, chunkZ, roofY, 0);
        addCeilingRiser(positions, startX, startZ, seed, chunkX, chunkZ, roofY, 1);
        addCeilingRiser(positions, startX, startZ, seed, chunkX, chunkZ, roofY, 2);
        addCeilingRiser(positions, startX, startZ, seed, chunkX, chunkZ, roofY, 3);

        // The Pillars biome is a continuous field of four-block-high columns.
        // Columns are aligned to world coordinates, with exactly two empty
        // blocks between neighboring columns in both horizontal directions.
        // This keeps the pattern seamless across chunk boundaries and lets it
        // continue for the full extent of its biome region.
        if (biome == RoomBiome.PILLARS) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int worldX = startX + x;
                    int worldZ = startZ + z;
                    if (Math.floorMod(worldX, 3) == 0 && Math.floorMod(worldZ, 3) == 0) {
                        for (int height = 1; height <= wallHeight; height++) {
                            mark(positions, startX, startZ, worldX,
                                    ROOM_FLOOR_Y + height, worldZ);
                        }
                    }
                }
            }
            return toPlan(positions, startX, startZ);
        }

        // Each shared border is calculated from its world coordinates, so both
        // neighboring rooms agree on the same wall segments and door openings.
        // Generate each shared boundary exactly once (north and west only).
        // Generating all four sides in every chunk created doubled, two-block walls.
        addBoundary(positions, startX, startZ, seed, chunkX, chunkZ, biome, cluster, 0);
        addBoundary(positions, startX, startZ, seed, chunkX, chunkZ, biome, cluster, 2);

        // Interior partitions are more common in Cubicles and especially Maze.
        SplittableRandom random = new SplittableRandom(mix(seed
                ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L ^ 0x6A09E667F3BCC909L));

        int interiorAttempts = biome == RoomBiome.DENSE_MAZE ? 20
                : biome == RoomBiome.MAZE ? 10
                : biome == RoomBiome.CUBICLES ? 8
                : biome == RoomBiome.THE_HALLS || biome == RoomBiome.HIGH_CEILINGS ? 6 : 2;

        for (int i = 0; i < interiorAttempts; i++) {
            if (random.nextDouble() >= biome.extraWallChance * cluster) {
                continue;
            }

            boolean alongX = random.nextBoolean();
            int fixed = 2 + random.nextInt(12);
            int from = random.nextInt(3);
            int length = 11 + random.nextInt(6);
            boolean doorway = length >= DOOR_WIDTH + 2
                    && random.nextDouble() < biome.doorwayChance;
            // Keep a full wall block at both ends of every doorway.
            int doorStart = from + 1
                    + random.nextInt(Math.max(1, length - DOOR_WIDTH - 1));

            for (int offset = from; offset < Math.min(15, from + length); offset++) {
                for (int height = 1; height <= wallHeight; height++) {
                    if (doorway && offset >= doorStart && offset < doorStart + DOOR_WIDTH
                            && height <= DOOR_HEIGHT) {
                        continue;
                    }
                    int x = alongX ? startX + offset : startX + fixed;
                    int z = alongX ? startZ + fixed : startZ + offset;
                    mark(positions, startX, startZ, x, ROOM_FLOOR_Y + height, z);
                }
            }
        }

        return toPlan(positions, startX, startZ);
    }

    private static List<BlockPos> toPlan(BitSet positions, int startX, int startZ) {
        List<BlockPos> plan = new ArrayList<>(positions.cardinality());
        // Use a corner floor block as the completion marker; the chunk center
        // is reserved for the 2x2 portal aperture in portal chunks.
        BlockPos completionMarker = new BlockPos(startX, ROOM_FLOOR_Y, startZ);
        for (int index = positions.nextSetBit(0); index >= 0; index = positions.nextSetBit(index + 1)) {
            int layer = index / 256;
            int cell = index % 256;
            BlockPos pos = new BlockPos(startX + cell % 16, ROOM_FLOOR_Y + layer, startZ + cell / 16);
            // The center floor block is the chunk-completion marker checked on
            // load. Place it last so an interrupted/partially generated chunk
            // is retried instead of being incorrectly treated as complete.
            if (!pos.equals(completionMarker)) plan.add(pos);
        }
        plan.add(completionMarker);
        return plan;
    }

    /**
     * side: 0=north, 1=south, 2=west, 3=east.
     * The shared edge seed makes generation identical from either chunk.
     */
    private static void addBoundary(BitSet positions, int startX, int startZ, long seed, int chunkX,
                                    int chunkZ, RoomBiome biome, double cluster, int side) {
        int neighborX = chunkX + (side == 2 ? -1 : side == 3 ? 1 : 0);
        int neighborZ = chunkZ + (side == 0 ? -1 : side == 1 ? 1 : 0);
        RoomBiome neighborBiome = biomeAt(seed, neighborX, neighborZ);
        double neighborCluster = clusterStrength(seed, neighborX, neighborZ);

        // A wall can continue from the neighboring room. The stronger of the
        // two room styles influences this shared boundary, creating long runs.
        double chance = Math.max(biome.wallChance * cluster,
                neighborBiome.wallChance * neighborCluster);
        double extension = Math.max(biome.extensionChance, neighborBiome.extensionChance);
        int wallHeight = (biome == RoomBiome.HIGH_CEILINGS || neighborBiome == RoomBiome.HIGH_CEILINGS)
                ? HIGH_WALL_HEIGHT : WALL_HEIGHT;
        long edgeX = side == 2 ? chunkX : side == 3 ? chunkX + 1L : chunkX;
        long edgeZ = side == 0 ? chunkZ : side == 1 ? chunkZ + 1L : chunkZ;
        long orientation = (side < 2) ? 0x4F1BBCDCBFA54001L : 0x369DEA0F31A53F85L;
        long edgeSeed = mix(seed ^ edgeX * 341873128712L
                ^ edgeZ * 132897987541L ^ orientation);
        SplittableRandom random = new SplittableRandom(edgeSeed);

        // One primary wall is possible on each side; extra segments make
        // rooms less uniform without forcing all four sides to be enclosed.
        int segments = 1;
        if (random.nextDouble() < chance * extension) segments++;
        if (random.nextDouble() < chance * 0.55) segments++;
        for (int segment = 0; segment < segments; segment++) {
            if (segment == 0 && random.nextDouble() >= chance) continue;
            if (segment > 0 && random.nextDouble() >= chance * 0.65) continue;

            int start = random.nextInt(0, 5);
            int length = 9 + random.nextInt(8 - start);
            boolean doorway = length >= DOOR_WIDTH + 2 && random.nextDouble()
                    < Math.max(biome.doorwayChance, neighborBiome.doorwayChance);
            // Door openings must not touch either end of a wall segment.
            int doorStart = start + 1
                    + random.nextInt(Math.max(1, length - DOOR_WIDTH - 1));

            for (int offset = start; offset < Math.min(16, start + length); offset++) {
                for (int height = 1; height <= wallHeight; height++) {
                    if (doorway && offset >= doorStart && offset < doorStart + DOOR_WIDTH
                            && height <= DOOR_HEIGHT) {
                        continue;
                    }
                    int x = (side < 2) ? chunkX * 16 + offset
                            : chunkX * 16 + (side == 2 ? 0 : 15);
                    int z = (side < 2) ? chunkZ * 16 + (side == 0 ? 0 : 15)
                            : chunkZ * 16 + offset;
                    mark(positions, startX, startZ, x, ROOM_FLOOR_Y + height, z);
                }
            }
        }
    }

    /**
     * Builds a vertical wall along a chunk edge when its ceiling is higher
     * than the neighboring chunk's ceiling (or vice versa).
     * side: 0=north, 1=south, 2=west, 3=east.
     */
    private static void addCeilingRiser(BitSet positions, int startX, int startZ,
                                        long seed, int chunkX, int chunkZ,
                                        int roofY, int side) {
        int neighborX = chunkX + (side == 2 ? -1 : side == 3 ? 1 : 0);
        int neighborZ = chunkZ + (side == 0 ? -1 : side == 1 ? 1 : 0);
        int neighborRoofY = getRoofY(seed, neighborX, neighborZ);
        int lowerRoof = Math.min(roofY, neighborRoofY);
        int upperRoof = Math.max(roofY, neighborRoofY);
        if (upperRoof - lowerRoof <= 1) return;

        for (int offset = 0; offset < 16; offset++) {
            int x = side == 2 ? startX : side == 3 ? startX + 15 : startX + offset;
            int z = side == 0 ? startZ : side == 1 ? startZ + 15 : startZ + offset;
            for (int y = lowerRoof + 1; y < upperRoof; y++) {
                mark(positions, startX, startZ, x, y, z);
            }
        }
    }

    private static void mark(BitSet positions, int startX, int startZ, int worldX, int y, int worldZ) {
        int x = worldX - startX, z = worldZ - startZ, layer = y - ROOM_FLOOR_Y;
        if (x >= 0 && x < 16 && z >= 0 && z < 16 && layer >= 0 && layer <= MAX_GENERATED_LAYER) {
            positions.set(layer * 256 + z * 16 + x);
        }
    }

    /**
     * Assigns chunks to irregular, variable-sized biome regions.
     *
     * Each cell contains one deterministic biome seed point. A weighted
     * Voronoi search gives regions different sizes, while low-frequency domain
     * warping bends their borders into connected spillover fingers instead of
     * square grid edges. Everything is derived from the world seed, so region
     * shapes remain stable across chunk loads and server restarts.
     */
    private static RoomBiome biomeAt(long seed, int chunkX, int chunkZ) {
        double warpedX = chunkX
                + valueNoise(seed ^ 0x243F6A8885A308D3L, chunkX, chunkZ, 6) * 3.4;
        double warpedZ = chunkZ
                + valueNoise(seed ^ 0x13198A2E03707344L, chunkX, chunkZ, 6) * 3.4;

        int cellX = Math.floorDiv(chunkX, REGION_CELL_SIZE);
        int cellZ = Math.floorDiv(chunkZ, REGION_CELL_SIZE);
        double bestScore = Double.POSITIVE_INFINITY;
        RoomBiome selected = RoomBiome.CUBICLES;

        // Search a generous neighborhood so even unusually large regions
        // cannot cause gaps or depend on which chunk happened to load first.
        for (int rz = cellZ - 2; rz <= cellZ + 2; rz++) {
            for (int rx = cellX - 2; rx <= cellX + 2; rx++) {
                long site = mix(seed ^ (long) rx * 0x632BE59BD9B4E019L
                        ^ (long) rz * 0x9E3779B97F4A7C15L
                        ^ 0xD1B54A32D192ED03L);
                double offsetX = 1.0 + unit(site) * (REGION_CELL_SIZE - 2.0);
                double offsetZ = 1.0 + unit(mix(site ^ 0xA4093822299F31D0L))
                        * (REGION_CELL_SIZE - 2.0);
                double centerX = rx * (double) REGION_CELL_SIZE + offsetX;
                double centerZ = rz * (double) REGION_CELL_SIZE + offsetZ;

                // Region scale ranges from compact pockets to broad territories.
                double size = 0.68 + unit(mix(site ^ 0x082EFA98EC4E6C89L)) * 0.62;
                double dx = warpedX - centerX;
                double dz = warpedZ - centerZ;
                double score = (dx * dx + dz * dz) / (size * size);
                if (score < bestScore) {
                    bestScore = score;
                    selected = biomeFromSeed(site);
                }
            }
        }
        return selected;
    }

    /** Weighted biome selection keeps the rarer layouts special. */
    private static RoomBiome biomeFromSeed(long value) {
        int roll = (int) Math.floor(unit(mix(value ^ 0x452821E638D01377L)) * 100.0);
        if (roll < 20) return RoomBiome.CUBICLES;
        if (roll < 35) return RoomBiome.GRAVEYARD;
        if (roll < 52) return RoomBiome.THE_HALLS;
        if (roll < 68) return RoomBiome.MAZE;
        if (roll < 78) return RoomBiome.DENSE_MAZE;
        if (roll < 88) return RoomBiome.HIGH_CEILINGS;
        return RoomBiome.PILLARS;
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    /** Smooth value noise in chunk coordinates, used to bend region borders. */
    private static double valueNoise(long seed, int x, int z, int scale) {
        int x0 = Math.floorDiv(x, scale);
        int z0 = Math.floorDiv(z, scale);
        double tx = smooth(Math.floorMod(x, scale) / (double) scale);
        double tz = smooth(Math.floorMod(z, scale) / (double) scale);
        double a = lattice(seed, x0, z0);
        double b = lattice(seed, x0 + 1, z0);
        double c = lattice(seed, x0, z0 + 1);
        double d = lattice(seed, x0 + 1, z0 + 1);
        double top = a + (b - a) * tx;
        double bottom = c + (d - c) * tx;
        return (top + (bottom - top) * tz) * 2.0 - 1.0;
    }

    private static double lattice(long seed, int x, int z) {
        long value = mix(seed ^ (long) x * 0x94D049BB133111EBL
                ^ (long) z * 0xBF58476D1CE4E5B9L);
        return unit(value);
    }

    private static double smooth(double value) {
        return value * value * (3.0 - 2.0 * value);
    }

    /** Coarse 4x4-chunk density cells form connected clusters or sparse gaps. */
    private static double clusterStrength(long seed, int chunkX, int chunkZ) {
        int cellX = Math.floorDiv(chunkX, CLUSTER_SIZE);
        int cellZ = Math.floorDiv(chunkZ, CLUSTER_SIZE);
        long value = mix(seed ^ (long) cellX * 0x94D049BB133111EBL
                ^ (long) cellZ * 0xBF58476D1CE4E5B9L ^ 0xA24BAED4963EE407L);
        double roll = (value >>> 11) * 0x1.0p-53;
        if (roll < 0.05) return 0.42; // occasional quieter pockets
        if (roll < 0.20) return 0.72; // medium-density transition areas
        return 1.0;                  // mostly dense, connected regions
    }

    public static void placeBlock(ServerLevel level, BlockPos pos) {
        int chunkX = Math.floorDiv(pos.getX(), 16);
        int chunkZ = Math.floorDiv(pos.getZ(), 16);
        int localX = Math.floorMod(pos.getX(), 16);
        int localZ = Math.floorMod(pos.getZ(), 16);

        if (pos.getY() == ROOM_FLOOR_Y
                && MazePortalPlacement.hasPortal(level.getSeed(), chunkX, chunkZ)
                && MazePortalPlacement.isOpening(localX, localZ)) {
            level.setBlock(pos, Blackrooms.MAZE_PORTAL_BLOCK.defaultBlockState(), 2);
            return;
        }

        int roofY = getRoofY(level.getSeed(), chunkX, chunkZ);
        if (pos.getY() == roofY && shouldPlaceFluorescentLight(level.getSeed(), pos.getX(), pos.getZ())) {
            level.setBlock(pos, Blackrooms.FLUORESCENT_LIGHT_BLOCK.defaultBlockState(), 2);
        } else if (pos.getY() == ROOM_FLOOR_Y || pos.getY() == roofY) {
            level.setBlock(pos, Blackrooms.BACKROOMS_BLOCK.defaultBlockState(), 2);
        } else {
            level.setBlock(pos, Blackrooms.BACKROOMS_WALL_BLOCK.defaultBlockState(), 2);
        }
    }

    /** Deterministic 4-by-4 ceiling-light grid with a 25% chance for each fixture to be missing. */
    private static boolean shouldPlaceFluorescentLight(long seed, int x, int z) {
        if (Math.floorMod(x, 4) != 1 || Math.floorMod(z, 4) != 1) return false;
        long fixtureSeed = mix(seed ^ (long) x * 341873128712L
                ^ (long) z * 132897987541L ^ 0x5DEECE66DL);
        return unit(fixtureSeed) >= 0.25;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
