package com.pickles315.blackrooms;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public final class Blackrooms implements ModInitializer {
    public static final String MOD_ID = "blackrooms";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Identifier BACKROOMS_BLOCK_ID = Identifier.fromNamespaceAndPath(MOD_ID, "backrooms_block");
    private static final ResourceKey<Block> BACKROOMS_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, BACKROOMS_BLOCK_ID);
    public static final Block BACKROOMS_BLOCK = new BackroomsBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                    .noOcclusion()
                    .setId(BACKROOMS_BLOCK_KEY)
    );

    // Higher throughput makes floors, walls, and the new roof finish sooner,
    // while still spreading placement over multiple server ticks.
    private static final int BLOCKS_PER_TICK = 512;
    private static final Map<ServerLevel, Queue<GenerationTask>> PENDING =
            new IdentityHashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                BACKROOMS_BLOCK_ID, BACKROOMS_BLOCK);

        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            // Never place a full room directly inside the chunk-load callback.
            if (generated) {
                List<BlockPos> plan = RoomWorldGenerator.createPlan(level, chunk);
                if (!plan.isEmpty()) {
                    PENDING.computeIfAbsent(level, ignored -> new ArrayDeque<>())
                            .add(new GenerationTask(level, plan.iterator()));
                }
            }
        });

        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            Queue<GenerationTask> queue = PENDING.get(level);
            if (queue == null) {
                return;
            }

            int remaining = BLOCKS_PER_TICK;
            while (remaining > 0 && !queue.isEmpty()) {
                GenerationTask task = queue.peek();

                while (remaining > 0 && task.positions.hasNext()) {
                    RoomWorldGenerator.placeBlock(task.level, task.positions.next());
                    remaining--;
                }

                if (!task.positions.hasNext()) {
                    queue.remove();
                }
            }

            if (queue.isEmpty()) {
                PENDING.remove(level);
            }
        });
    }

    private record GenerationTask(ServerLevel level, Iterator<BlockPos> positions) {
    }
}
