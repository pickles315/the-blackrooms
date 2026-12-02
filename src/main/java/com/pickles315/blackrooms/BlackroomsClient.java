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
        if (hide == lastHidden) {
            return;
        }

        lastHidden = hide;
        BackroomsClientState.hideBackroomsBlocks = hide;

        // RenderShape is global state, so every already-loaded chunk section
        // must be rebuilt. Touching one floor block per chunk left stale meshes
        // behind, producing large invisible patches after crossing the height.
        if (client.levelRenderer != null) {
            client.levelRenderer.invalidateCompiledGeometry(
                    client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
        }
    }
}
