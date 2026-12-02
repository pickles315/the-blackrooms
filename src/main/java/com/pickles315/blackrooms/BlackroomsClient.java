package com.pickles315.blackrooms;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Client-side player-height visibility control for Backrooms blocks. */
public final class BlackroomsClient implements ClientModInitializer {
    private static final double VISIBLE_Y = RoomWorldGenerator.ROOM_FLOOR_Y + 1.0;
    private static final int BACKROOMS_SECTION_Y = Math.floorDiv(RoomWorldGenerator.ROOM_FLOOR_Y, 16);
    private static final int MAX_RENDER_DISTANCE_CHUNKS = 32;
    private boolean lastHidden = true;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::updateVisibility);
    }

    private void updateVisibility(Minecraft client) {
        boolean hide = client.player == null || client.level == null || client.player.getY() < VISIBLE_Y;
        if (hide == lastHidden) return;

        lastHidden = hide;
        BackroomsClientState.hideBackroomsBlocks = hide;

        // In 26.2 chunk section dirtiness belongs to WorldExtractor, not
        // WorldRenderer. Explicitly dirty the section containing the floor,
        // roof and room walls so their meshes are rebuilt without block edits.
        if (client.levelExtractor != null && client.player != null) {
            int centerX = client.player.chunkPosition().x();
            int centerZ = client.player.chunkPosition().z();
            client.levelExtractor.setSectionRangeDirty(
                    centerX - MAX_RENDER_DISTANCE_CHUNKS, BACKROOMS_SECTION_Y, centerZ - MAX_RENDER_DISTANCE_CHUNKS,
                    centerX + MAX_RENDER_DISTANCE_CHUNKS, BACKROOMS_SECTION_Y, centerZ + MAX_RENDER_DISTANCE_CHUNKS);
        }
    }
}
