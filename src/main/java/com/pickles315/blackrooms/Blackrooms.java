package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.Commands;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.world.phys.Vec3;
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
import java.util.UUID;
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

    private static final Identifier BACKROOMS_WALL_BLOCK_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "backrooms_wall");
    private static final ResourceKey<Block> BACKROOMS_WALL_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, BACKROOMS_WALL_BLOCK_ID);
    public static final Block BACKROOMS_WALL_BLOCK = new BackroomsBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                    .noOcclusion()
                    .forceSolidOff()
                    .isViewBlocking((state, level, pos) -> false)
                    .setId(BACKROOMS_WALL_BLOCK_KEY)
    );

    private static final Identifier FLUORESCENT_LIGHT_BLOCK_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "fluorescent_light");
    private static final ResourceKey<Block> FLUORESCENT_LIGHT_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, FLUORESCENT_LIGHT_BLOCK_ID);
    public static final Block FLUORESCENT_LIGHT_BLOCK = new BackroomsBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                    .noOcclusion()
                    .forceSolidOff()
                    .isViewBlocking((state, level, pos) -> false)
                    .lightLevel(state -> 15)
                    .setId(FLUORESCENT_LIGHT_BLOCK_KEY)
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
    private static final Map<UUID, NoclipState> NOCLIP_PLAYERS = new java.util.HashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("The Blackrooms is initializing...");

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("noclip")
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
                                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                        "Noclip can only be started from the Overworld."));
                                return 0;
                            }
                            if (player.getY() >= RoomWorldGenerator.ROOM_FLOOR_Y - 20) {
                                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                        "You need to be in the normal Overworld to noclip."));
                                return 0;
                            }
                            if (NOCLIP_PLAYERS.containsKey(player.getUUID())) {
                                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                        "Noclip is already active."));
                                return 0;
                            }

                            player.noPhysics = true;
                            player.setNoGravity(false);
                            player.setDeltaMovement(0.0, -0.65, 0.0);
                            NOCLIP_PLAYERS.put(player.getUUID(), new NoclipState(NoclipStage.DESCENDING));
                            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                    "Reality is starting to give way..."));
                            return 1;
                        })));
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                BACKROOMS_BLOCK_ID, BACKROOMS_BLOCK);
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                BACKROOMS_WALL_BLOCK_ID, BACKROOMS_WALL_BLOCK);
        net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK,
                FLUORESCENT_LIGHT_BLOCK_ID, FLUORESCENT_LIGHT_BLOCK);

        registerBlockItem(BACKROOMS_BLOCK_ID, BACKROOMS_BLOCK);
        registerBlockItem(BACKROOMS_WALL_BLOCK_ID, BACKROOMS_WALL_BLOCK);
        registerBlockItem(FLUORESCENT_LIGHT_BLOCK_ID, FLUORESCENT_LIGHT_BLOCK);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> {
            entries.accept(BACKROOMS_BLOCK);
            entries.accept(BACKROOMS_WALL_BLOCK);
            entries.accept(FLUORESCENT_LIGHT_BLOCK);
        });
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
                    NoclipState noclip = NOCLIP_PLAYERS.get(player.getUUID());
                    if (noclip != null) {
                        if (noclip.stage == NoclipStage.DESCENDING && player.getY() <= -58.0) {
                            // The suffocation overlay naturally masks the transition while
                            // noPhysics lets the player pass through ordinary Overworld terrain.
                            player.setNoGravity(true);
                            player.setDeltaMovement(Vec3.ZERO);
                            player.teleportTo(level, player.getX(), 340.0, player.getZ(),
                                    Set.of(), player.getYRot(), player.getXRot(), true);
                            noclip.stage = NoclipStage.WAITING_FOR_BACKROOMS;
                        } else if (noclip.stage == NoclipStage.WAITING_FOR_BACKROOMS) {
                            int chunkX = player.chunkPosition().x();
                            int chunkZ = player.chunkPosition().z();
                            BlockPos marker = new BlockPos(chunkX * 16,
                                    RoomWorldGenerator.ROOM_FLOOR_Y, chunkZ * 16);
                            if (level.getBlockState(marker).is(BACKROOMS_BLOCK)) {
                                noclip.roofY = RoomWorldGenerator.getRoofY(level.getSeed(), chunkX, chunkZ);
                                noclip.openX = BlockPos.containing(player.position()).getX();
                                noclip.openZ = BlockPos.containing(player.position()).getZ();
                                double landingX = noclip.openX + 0.5;
                                double landingZ = noclip.openZ + 0.5;
                                player.teleportTo(level, landingX, 340.0, landingZ,
                                        Set.of(), player.getYRot(), player.getXRot(), true);
                                for (int dx = 0; dx < 2; dx++) {
                                    for (int dz = 0; dz < 2; dz++) {
                                        level.setBlock(new BlockPos(noclip.openX + dx, noclip.roofY,
                                                noclip.openZ + dz), Blocks.AIR.defaultBlockState(), 3);
                                    }
                                }
                                player.setNoGravity(false);
                                player.setDeltaMovement(0.0, -0.25, 0.0);
                                noclip.stage = NoclipStage.ENTERING_BACKROOMS;
                            }
                        } else if (noclip.stage == NoclipStage.ENTERING_BACKROOMS
                                && player.getY() < noclip.roofY - 1.5) {
                            // Restore the ceiling behind the player to hide the entry hole.
                            for (int dx = 0; dx < 2; dx++) {
                                for (int dz = 0; dz < 2; dz++) {
                                    level.setBlock(new BlockPos(noclip.openX + dx, noclip.roofY,
                                            noclip.openZ + dz), BACKROOMS_BLOCK.defaultBlockState(), 3);
                                }
                            }
                            player.noPhysics = false;
                            player.setNoGravity(false);
                            player.setDeltaMovement(0.0, -0.08, 0.0);
                            NOCLIP_PLAYERS.remove(player.getUUID());
                            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                                    "You have fallen into the Backrooms."));
                        }
                    }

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
                            // Build a real 3D shaft and the maze directly below this
                            // opening. No camera trick or dimension/coordinate jump:
                            // vanilla renders the geometry through the 2x2 hole.
                            MazeWorldGenerator.preparePortal(level, chunkX, chunkZ);
                        }
                    } else if (y >= MazeWorldGenerator.MAZE_FLOOR_Y - 8
                            && y <= RoomWorldGenerator.ROOM_FLOOR_Y + 2) {
                        int cellX = Math.floorDiv((int) Math.floor(player.getX()), MazeWorldGenerator.CELL_SIZE);
                        int cellZ = Math.floorDiv((int) Math.floor(player.getZ()), MazeWorldGenerator.CELL_SIZE);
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

    private static void registerBlockItem(Identifier id, Block block) {
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        Item item = new BlockItem(block, new Item.Properties().setId(itemKey));
        net.minecraft.core.Registry.register(BuiltInRegistries.ITEM, id, item);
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

    private enum NoclipStage {
        DESCENDING,
        WAITING_FOR_BACKROOMS,
        ENTERING_BACKROOMS
    }

    private static final class NoclipState {
        private NoclipStage stage;
        private int roofY;
        private int openX;
        private int openZ;

        private NoclipState(NoclipStage stage) {
            this.stage = stage;
        }
    }

    private record GenerationTask(ServerLevel level, int chunkX, int chunkZ,
                                  Iterator<BlockPos> positions) {}
}
