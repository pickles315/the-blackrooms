package com.pickles315.blackrooms;

/**
 * Stable, seed-based placement for the extremely rare floor maze portals.
 * One portal is selected per 1,000 chunks on average; the result never rerolls
 * when a chunk is unloaded or the server is restarted.
 */
public final class MazePortalPlacement {
    public static final int SIZE = 2;
    public static final int LOCAL_MIN = 7;

    private MazePortalPlacement() {}

    public static boolean hasPortal(long seed, int chunkX, int chunkZ) {
        long value = seed
                ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L
                ^ 0x6A09E667F3BCC909L;
        return Math.floorMod(mix(value), 1000L) == 0L;
    }

    public static boolean isOpening(int localX, int localZ) {
        return localX >= LOCAL_MIN && localX < LOCAL_MIN + SIZE
                && localZ >= LOCAL_MIN && localZ < LOCAL_MIN + SIZE;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
