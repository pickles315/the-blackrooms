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
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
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
                    .forceSolidOff()
                    .isViewBlocking((state, level, pos) -> false)
                    .setId(BACKROOMS_BLOCK_KEY)
    );

    private static final Identifier MAZE_PORTAL_BLOCK_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "maze_portal");
    private static final ResourceKey<Block> MAZE_PORTAL_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, MAZE_PORTAL_BLOCK_ID);
    public static final Block MAZE_PORTAL_BLOCK = new MazePortalBlock(
            BlockBehaviour.Properties.of()
                    .noCollision()
                    .noOcclusion()
                    .setId(MAZE_PORTAL_BLOCK_KEY)
    );

    private static final int MAX_BLOCKS_PER_TICK = 8192;
    private static final long GENERATION_BUDGET_NANOS = 8_000_000L;
    private static final int MAX_BLOCKS_PER_TASK_PER_TICK = 256;
    private static final ExecutorService PLANNER = Executors.newFixedThreadPool(
            Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), runnable -> {
                Thread thread = new Thread(runnable, "blackrooms-planner");
                thread.setDaemon(true);
                return thread;
            });
    private static final Map<ServerLevel, List<GenerationTask>> PENDING =
            new IdentityHashMap<>();
    private static final Map<ServerLevel, Set<Long>> SCHEDULED_CHUNKS =
            new IdentityHashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                BACKROOMS_BLOCK_ID, BACKROOMS_BLOCK);
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                MAZE_PORTAL_BLOCK_ID, MAZE_PORTAL_BLOCK);

        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;

            int chunkX = chunk.getPos().x();
            int chunkZ = chunk.getPos().z();

            // Do not rely on the 'generated' flag: chunks created before the mod
            // was installed (or loaded from an existing save) also need their
            // Backrooms sections populated. The center floor block is a stable
            // marker because every generated Backrooms chunk has one.
            BlockPos marker = new BlockPos(chunkX * 16,
                    RoomWorldGenerator.ROOM_FLOOR_Y, chunkZ * 16);
            if (chunk.getBlockState(marker).is(BACKROOMS_BLOCK)) return;

            long chunkKey = net.minecraft.world.level.ChunkPos.pack(chunkX, chunkZ);
            Set<Long> scheduled = SCHEDULED_CHUNKS.computeIfAbsent(level, ignored -> new HashSet<>());
            if (!scheduled.add(chunkKey)) return;

            long seed = level.getSeed();
            CompletableFuture.supplyAsync(() -> RoomWorldGenerator.createPlan(seed, chunkX, chunkZ), PLANNER)
                    .whenComplete((plan, error) -> level.getServer().execute(() -> {
                        if (error != null || plan == null || plan.isEmpty()) {
                            Set<Long> active = SCHEDULED_CHUNKS.get(level);
                            if (active != null) active.remove(chunkKey);
                            if (error != null) LOGGER.error("Failed to plan Backrooms chunk {}, {}", chunkX, chunkZ, error);
                            return;
                        }
                        PENDING.computeIfAbsent(level, ignored -> new ArrayList<>())
                                .add(new GenerationTask(level, chunkX, chunkZ, plan.iterator()));
                    }));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) continue;
                for (ServerPlayer player : level.players()) {
                    double y = player.getY();
                    if (y < RoomWorldGenerator.ROOM_FLOOR_Y - 1.0) {
                        int chunkX = player.chunkPosition().x();
                        int chunkZ = player.chunkPosition().z();
                        int blockX = BlockPos.containing(player.position()).getX();
                        int blockZ = BlockPos.containing(player.position()).getZ();
                        int localX = Math.floorMod(blockX, 16);
                        int localZ = Math.floorMod(blockZ, 16);
                        if (MazePortalPlacement.hasPortal(level.getSeed(), chunkX, chunkZ)
                                && MazePortalPlacement.isOpening(localX, localZ)) {
                            MazeWorldGenerator.prepare(level, 0, 0, 3);
                            player.teleportTo(level, MazeWorldGenerator.MAZE_ORIGIN_X + 1.5,
                                    MazeWorldGenerator.MAZE_FLOOR_Y + 1.0,
                                    MazeWorldGenerator.MAZE_ORIGIN_Z + 1.5, Collections.emptySet(), player.getYRot(), 0.0F, true);
                        }
                    } else if (y >= MazeWorldGenerator.MAZE_FLOOR_Y - 5
                            && y <= MazeWorldGenerator.MAZE_FLOOR_Y + 8) {
                        int cellX = Math.floorDiv((int) Math.floor(player.getX()) - MazeWorldGenerator.MAZE_ORIGIN_X, MazeWorldGenerator.CELL_SIZE);
                        int cellZ = Math.floorDiv((int) Math.floor(player.getZ()) - MazeWorldGenerator.MAZE_ORIGIN_Z, MazeWorldGenerator.CELL_SIZE);
                        MazeWorldGenerator.prepare(level, cellX, cellZ, 3);
                    }
                }
            }
        });

        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            List<GenerationTask> queue = PENDING.get(level);
            if (queue == null || queue.isEmpty()) return;

            long deadline = System.nanoTime() + GENERATION_BUDGET_NANOS;
            int placed = 0;
            while (placed < MAX_BLOCKS_PER_TICK && System.nanoTime() < deadline && !queue.isEmpty()) {
                // Always spend work on the chunk nearest to a player first.
                // FIFO generation let distant chunks consume the entire queue,
                // leaving the player standing at the unfinished world edge.
                GenerationTask task = nearestTask(level, queue);
                int taskPlaced = 0;
                while (placed < MAX_BLOCKS_PER_TICK
                        && taskPlaced < MAX_BLOCKS_PER_TASK_PER_TICK
                        && System.nanoTime() < deadline
                        && task.positions.hasNext()) {
                    RoomWorldGenerator.placeBlock(task.level, task.positions.next());
                    placed++;
                    taskPlaced++;
                }
                if (!task.positions.hasNext()) {
                    queue.remove(task);
                    Set<Long> active = SCHEDULED_CHUNKS.get(level);
                    if (active != null) active.remove(net.minecraft.world.level.ChunkPos.pack(task.chunkX, task.chunkZ));
                }
            }
            if (queue.isEmpty()) PENDING.remove(level);
        });
    }

    private static GenerationTask nearestTask(ServerLevel level, List<GenerationTask> tasks) {
        GenerationTask nearest = tasks.get(0);
        double bestDistance = Double.POSITIVE_INFINITY;
        for (GenerationTask task : tasks) {
            double centerX = task.chunkX * 16.0 + 8.0;
            double centerZ = task.chunkZ * 16.0 + 8.0;
            double distance = Double.POSITIVE_INFINITY;
            for (var player : level.players()) {
                double dx = player.getX() - centerX;
                double dz = player.getZ() - centerZ;
                distance = Math.min(distance, dx * dx + dz * dz);
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = task;
            }
        }
        return nearest;
    }

    private record GenerationTask(ServerLevel level, int chunkX, int chunkZ,
                                  Iterator<BlockPos> positions) {}
}
