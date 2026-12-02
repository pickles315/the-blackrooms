package com.pickles315.blackrooms;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point for The Blackrooms.
 *
 * World generation, dimension setup, and gameplay systems will be added
 * in later development phases.
 */
public final class Blackrooms implements ModInitializer {
    public static final String MOD_ID = "blackrooms";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");
    }
}
// Build trigger: validate source changes with CI.

// Trigger a fresh CI build after the release workflow YAML correction.
