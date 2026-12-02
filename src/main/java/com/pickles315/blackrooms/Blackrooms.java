package com.pickles315.blackrooms;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;

public final class Blackrooms implements ModInitializer {
    public static final String MOD_ID = "blackrooms";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final int BLOCKS_PER_TICK = 64;
    private static final Queue<GenerationTask> PENDING = new ArrayDeque<>();

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");

        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            // Never place hundreds of blocks inside the chunk-load callback.
            // Spawn selection can load chunks before normal server ticking begins.
            if (generated) {
                List<BlockPos> plan = RoomWorldGenerator.createPlan(level, chunk);
                if (!plan.isEmpty()) {
                    PENDING.add(new GenerationTask(level, plan.iterator()));
                }
            }
        });

        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            int remaining = BLOCKS_PER_TICK;
            while (remaining > 0 && !PENDING.isEmpty()) {
                GenerationTask task = PENDING.peek();
                if (task.level != level) {
                    // Leave tasks belonging to another world for that world's tick.
                    break;
                }

                while (remaining > 0 && task.positions.hasNext()) {
                    RoomWorldGenerator.placeBlock(task.level, task.positions.next());
                    remaining--;
                }

                if (!task.positions.hasNext()) {
                    PENDING.remove();
                }
            }
        });
    }

    private record GenerationTask(ServerLevel level, Iterator<BlockPos> positions) {
    }
}
