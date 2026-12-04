package com.pickles315.blackrooms;

import dev.vfxweaver.api.VFXAPI;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

import java.util.Map;

/** Client-side player-height visibility and fluorescent bloom controls. */
public final class BlackroomsClient implements ClientModInitializer {
    private static final double VISIBLE_Y = RoomWorldGenerator.ROOM_FLOOR_Y + 1.0;
    private static final double BLOOM_MAX_Y = RoomWorldGenerator.ROOM_FLOOR_Y + 12.0;
    private static final int BACKROOMS_SECTION_Y = Math.floorDiv(RoomWorldGenerator.ROOM_FLOOR_Y, 16);
    private static final int MAX_RENDER_DISTANCE_CHUNKS = 32;

    private static final Identifier FLUORESCENT_BLOOM_ID =
            Identifier.fromNamespaceAndPath(Blackrooms.MOD_ID, "fluorescent_bloom");
    private static final Map<String, Float> FLUORESCENT_BLOOM_PARAMETERS = Map.of(
            "intensity", 0.20f,
            "threshold", 0.62f,
            "radius", 2.4f
    );
    private static final String FLUORESCENT_BLOOM_DEFINITION = """
            {
              "type": "bloom",
              "duration": 20,
              "persistent": true,
              "loop": false,
              "fade_ticks": 0,
              "params": {
                "intensity": 0.20,
                "threshold": 0.62,
                "radius": 2.4
              }
            }
            """;

    private boolean lastHidden = true;
    private boolean bloomActive;

    @Override
    public void onInitializeClient() {
        // This is a real screen-space bloom pass, not a shader-pack texture hint.
        // Register it under our own id so stopping it never stops another mod's bloom.
        VFXAPI.registerDefinitions(Map.of(FLUORESCENT_BLOOM_ID, FLUORESCENT_BLOOM_DEFINITION));
        ClientTickEvents.END_CLIENT_TICK.register(this::updateVisibility);
    }

    private void updateVisibility(Minecraft client) {
        boolean inBackrooms = client.player != null
                && client.level != null
                && client.level.dimension() == Level.OVERWORLD
                && client.player.getY() >= VISIBLE_Y
                && client.player.getY() <= BLOOM_MAX_Y;

        if (inBackrooms && !bloomActive) {
            // Negative duration keeps the subtle bloom active for the whole visit.
            // The high threshold keeps the effect focused on the bright white fixtures.
            bloomActive = VFXAPI.playEffect(FLUORESCENT_BLOOM_ID, -1, FLUORESCENT_BLOOM_PARAMETERS);
        } else if (!inBackrooms && bloomActive) {
            VFXAPI.stopEffect(FLUORESCENT_BLOOM_ID);
            bloomActive = false;
        }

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
