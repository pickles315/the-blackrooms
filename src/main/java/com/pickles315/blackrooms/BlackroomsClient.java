package com.pickles315.blackrooms;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;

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

            // Mark the nearby generated floor sections dirty so Minecraft rebuilds
            // their meshes using the new conditional render shape.
            if (client.levelRenderer != null && client.level != null && client.player != null) {
                int playerX = client.player.blockPosition().getX();
                int playerZ = client.player.blockPosition().getZ();
                int radius = 128;
                for (int x = playerX - radius; x <= playerX + radius; x += 16) {
                    for (int z = playerZ - radius; z <= playerZ + radius; z += 16) {
                        BlockPos pos = new BlockPos(x, RoomWorldGenerator.ROOM_FLOOR_Y, z);
                        BlockState state = client.level.getBlockState(pos);
                        if (state.getBlock() == Blackrooms.BACKROOMS_BLOCK) {
                            client.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            client.level.setBlock(pos, state, 3);
                        }
                    }
                }
            }
        }
    }
}
