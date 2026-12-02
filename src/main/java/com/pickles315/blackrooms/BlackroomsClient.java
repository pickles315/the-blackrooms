package com.pickles315.blackrooms;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Client-side player-height visibility control for Backrooms blocks. */
public final class BlackroomsClient implements ClientModInitializer {
    private static final double VISIBLE_Y = RoomWorldGenerator.ROOM_FLOOR_Y + 1.0;
    private boolean lastHidden = true;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::updateVisibility);
    }

    private void updateVisibility(Minecraft client) {
        boolean hide = client.player == null || client.level == null || client.player.getY() < VISIBLE_Y;
        if (hide != lastHidden) {
            lastHidden = hide;
            BackroomsClientState.hideBackroomsBlocks = hide;
            if (client.levelRenderer != null) {
                int x = client.player.blockPosition().getX();
                int z = client.player.blockPosition().getZ();
                int radius = 128;
                client.levelRenderer.setBlocksDirty(
                        x - radius, RoomWorldGenerator.ROOM_FLOOR_Y, z - radius,
                        x + radius, RoomWorldGenerator.ROOM_ROOF_Y, z + radius);
            }
        }
    }
}
