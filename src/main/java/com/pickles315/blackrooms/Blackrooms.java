package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.server.level.ServerLevel;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

    private static final int MAX_BLOCKS_PER_TICK = 8192;
    private static final long GENERATION_BUDGET_NANOS = 6_000_000L;
    private static final ExecutorService PLANNER = Executors.newFixedThreadPool(
            Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), runnable -> {
                Thread thread = new Thread(runnable, "blackrooms-planner");
                thread.setDaemon(true);
                return thread;
            });
    private static final Map<ServerLevel, Queue<GenerationTask>> PENDING =
            new IdentityHashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                BACKROOMS_BLOCK_ID, BACKROOMS_BLOCK);

        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;

            int chunkX = chunk.getPos().x();
            int chunkZ = chunk.getPos().z();

            // Do not rely on the 'generated' flag: chunks created before the mod
            // was installed (or loaded from an existing save) also need their
            // Backrooms sections populated. The center floor block is a stable
            // marker because every generated Backrooms chunk has one.
            BlockPos marker = new BlockPos(chunkX * 16 + 8,
                    RoomWorldGenerator.ROOM_FLOOR_Y, chunkZ * 16 + 8);
            if (chunk.getBlockState(marker).is(BACKROOMS_BLOCK)) return;

            long seed = level.getSeed();
            CompletableFuture.supplyAsync(() -> RoomWorldGenerator.createPlan(seed, chunkX, chunkZ), PLANNER)
                    .thenAccept(plan -> level.getServer().execute(() -> {
                        if (!plan.isEmpty()) {
                            PENDING.computeIfAbsent(level, ignored -> new ArrayDeque<>())
                                    .add(new GenerationTask(level, plan.iterator()));
                        }
                    }));
        });

        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            Queue<GenerationTask> queue = PENDING.get(level);
            if (queue == null) return;

            long deadline = System.nanoTime() + GENERATION_BUDGET_NANOS;
            int placed = 0;
            while (placed < MAX_BLOCKS_PER_TICK
                    && System.nanoTime() < deadline
                    && !queue.isEmpty()) {
                GenerationTask task = queue.peek();
                while (placed < MAX_BLOCKS_PER_TICK
                        && System.nanoTime() < deadline
                        && task.positions.hasNext()) {
                    RoomWorldGenerator.placeBlock(task.level, task.positions.next());
                    placed++;
                }
                if (!task.positions.hasNext()) queue.remove();
            }
            if (queue.isEmpty()) PENDING.remove(level);
        });
    }

    private record GenerationTask(ServerLevel level, Iterator<BlockPos> positions) {}
}
