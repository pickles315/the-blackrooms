package com.pickles315.blackrooms;

/** Shared client rendering state, updated by the client tick handler. */
public final class BackroomsClientState {
    public static volatile boolean hideBackroomsBlocks = true;
    private BackroomsClientState() {}
}
