package com.pickles315.blackrooms;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Blackrooms implements ModInitializer {
    public static final String MOD_ID = "blackrooms";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            // Only build rooms when Minecraft creates a brand-new chunk.
            // Rebuilding them every time a chunk is loaded causes severe lag.
            if (generated) {
                RoomWorldGenerator.generate(level, chunk);
            }
        });
    }
}
