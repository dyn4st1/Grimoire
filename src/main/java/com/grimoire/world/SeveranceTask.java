package com.grimoire.world;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * Progressive, chunk-section plane-voxelized, time-budgeted World Severance execution task (v0.3.0).
 *
 * Key engineering architecture:
 * - At release, snapshots ONLY currently loaded chunks intersecting the cutting plane (NEVER force-loads chunks).
 * - Skips all empty/air 16x16x16 chunk sections (`section.hasOnlyAir()`) immediately — eliminating sky waste.
 * - Sorts intersecting non-empty sections strictly from near to far along the caster's gaze axis F.
 * - Lazily voxelizes each 16x16x16 section on demand via closed-form plane equations (`voxelizeChunkSection`),
 *   keeping memory footprint tiny and avoiding multi-million-voxel giant AABB scans.
 * - Enforces BOTH per-tick block count (`maxBlocksPerTick`) and wall-clock time budget (`maxTickTimeBudgetMs`)
 *   plus a high-capacity configurable safety limit (`maxTotalBlocksPerCast`, default 180,000).
 * - Executes intersecting entities across the full visible cutting plane promptly as the visual wave sweeps,
 *   while physical terrain destruction continues smoothly in batches without freezing the server.
 */
public final class SeveranceTask {
    private static final int MAX_BOUNDARY_UPDATES_PER_TICK = 480;
    private static final int MAX_REPRESENTATIVE_SAMPLES_PER_PACKET = 18;
    private static final int MAX_TOTAL_REPRESENTATIVE_SAMPLES = 96;

    private record SectionWorkItem(int chunkX, int chunkZ, int sectionMinY, double minForward) {}

    private final int castId;
    private final ServerLevel level;
    private final UUID casterId;
    private final boolean enforceOnlinePlayerPermission;
    private final SeveranceGeometry geometry;
    private final boolean terrainDestructionEnabled;
    private final boolean blockDropsEnabled;
    private final int maxDropEntities;
    private final int maxBlocksPerTick;
    private final long maxTickBudgetNanos;
    private final int maxTotalBlocks;
    private final double targetPropagationTicks;
    private final Set<ResourceLocation> extraProtectedBlocks;

    private final List<SectionWorkItem> sectionQueue = new ArrayList<>();
    private int currentSectionCursor = 0;
    private final LongArrayList currentSectionBlocks = new LongArrayList(512);
    private int currentBlockInSection = 0;

    private int ticksActive = 0;
    private int totalBlocksDestroyed = 0;
    private int totalDropsSpawned = 0;
    private int totalEntitiesDamaged = 0;
    private int totalRepresentativeSamplesSent = 0;
    private double currentWaveForward;
    private double visualWaveForward;
    private boolean finished = false;
    private boolean capReachedLogged = false;

    private final Set<UUID> damagedEntities = new HashSet<>();
    private final LongOpenHashSet pendingBoundaryNeighbors = new LongOpenHashSet(512);
    private final LongOpenHashSet removedSet = new LongOpenHashSet(4096);
    private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos mutableNeighbor = new BlockPos.MutableBlockPos();

    public SeveranceTask(
            int castId,
            ServerLevel level,
            UUID casterId,
            SeveranceGeometry geometry,
            Executor unusedExecutor
    ) {
        this(castId, level, casterId, geometry, true);
    }

    public SeveranceTask(
            int castId,
            ServerLevel level,
            UUID casterId,
            SeveranceGeometry geometry,
            boolean enforceOnlinePlayerPermission
    ) {
        this.castId = castId;
        this.level = level;
        this.casterId = casterId;
        this.enforceOnlinePlayerPermission = enforceOnlinePlayerPermission;
        this.geometry = geometry;
        this.terrainDestructionEnabled = ServerConfig.terrainDestruction();
        this.blockDropsEnabled = ServerConfig.blockDrops();
        this.maxDropEntities = ServerConfig.maxDropEntitiesPerCast();
        this.maxBlocksPerTick = ServerConfig.maxBlocksPerTick();
        this.maxTickBudgetNanos = (long) (ServerConfig.maxTickTimeBudgetMs() * 1_000_000.0);
        this.maxTotalBlocks = ServerConfig.maxTotalBlocksPerCast();
        this.targetPropagationTicks = Math.max(4.0, ServerConfig.targetPropagationSeconds() * 20.0);
        this.extraProtectedBlocks = BlockDestructionHandler.resolveExtraProtectedBlocks();
        this.currentWaveForward = geometry.getStartDistance();
        this.visualWaveForward = geometry.getStartDistance();

        if (this.terrainDestructionEnabled) {
            collectLoadedIntersectingSections();
        }
    }

    /**
     * Collects only loaded, non-empty 16x16x16 chunk sections intersecting the cutting plane,
     * sorted strictly from nearest to farthest along the forward gaze axis.
     * Executes in < 1 ms on the server thread without ever loading a single unloaded chunk.
     */
    private void collectLoadedIntersectingSections() {
        int minBuildY = level.getMinBuildHeight();
        int maxBuildY = level.getMaxBuildHeight();

        // Bound chunk search by BOTH the geometry broad-phase AABB AND loaded view distance around origin
        AABB broad = geometry.getBroadPhaseAABB();
        int originChunkX = (int) Math.floor(geometry.getOrigin().x) >> 4;
        int originChunkZ = (int) Math.floor(geometry.getOrigin().z) >> 4;
        int maxSearchChunks = Math.max(4, (int) Math.ceil(geometry.getMaxDistance() / 16.0) + 2);

        int minCx = Math.max(originChunkX - maxSearchChunks, ((int) Math.floor(broad.minX)) >> 4);
        int maxCx = Math.min(originChunkX + maxSearchChunks, ((int) Math.floor(broad.maxX)) >> 4);
        int minCz = Math.max(originChunkZ - maxSearchChunks, ((int) Math.floor(broad.minZ)) >> 4);
        int maxCz = Math.min(originChunkZ + maxSearchChunks, ((int) Math.floor(broad.maxZ)) >> 4);

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                // Fast column OBB-SAT cull before touching chunk map
                if (!geometry.intersectsChunkColumn(cx, cz, minBuildY, maxBuildY)) {
                    continue;
                }
                // Strictly never force-load unloaded chunks
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }

                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section == null || section.hasOnlyAir()) {
                        continue;
                    }
                    int sectionMinY = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (!geometry.intersectsChunkSection(cx, cz, sectionMinY)) {
                        continue;
                    }
                    double minF = geometry.estimateSectionMinForward(cx, cz, sectionMinY);
                    sectionQueue.add(new SectionWorkItem(cx, cz, sectionMinY, minF));
                }
            }
        }

        sectionQueue.sort(Comparator.comparingDouble(SectionWorkItem::minForward));
    }

    public int getCastId() { return castId; }
    public ServerLevel getLevel() { return level; }
    public boolean isFinished() { return finished; }
    public int getQueuedSectionCount() { return sectionQueue.size(); }

    /**
     * Advances this task by one server tick within strict block-count and wall-clock time budgets.
     * Must ONLY be called on the main server thread.
     */
    public void tick() {
        if (finished) return;

        ticksActive++;
        long startNanos = System.nanoTime();
        @Nullable ServerPlayer caster = level.getServer().getPlayerList().getPlayer(casterId);

        if (enforceOnlinePlayerPermission) {
            if (caster == null || caster.isRemoved() || caster.serverLevel() != level || caster.isSpectator()) {
                flushBoundaryUpdates(startNanos);
                finished = pendingBoundaryNeighbors.isEmpty();
                return;
            }
        }

        // Visual & entity sweep progresses swiftly across the entire visible plane (~0.65s),
        // ensuring entities hit by the slash are executed synchronously with the flash/wavefront.
        double frac = Math.min(1.0, (double) ticksActive / targetPropagationTicks);
        double targetForward = geometry.getStartDistance()
                + (geometry.getMaxDistance() - geometry.getStartDistance()) * frac;
        visualWaveForward = Math.max(visualWaveForward, targetForward);

        totalEntitiesDamaged += EntityDamageHandler.damageEntitiesUpToForward(
                level, caster, casterId, geometry, visualWaveForward, damagedEntities
        );

        // If terrain destruction is disabled or no loaded solid sections intersect, complete after entity sweep
        if (!terrainDestructionEnabled || sectionQueue.isEmpty()) {
            currentWaveForward = visualWaveForward;
            sendProgressUpdate(List.of());
            if (frac >= 1.0) {
                finished = true;
            }
            return;
        }

        int blocksDestroyedThisTick = 0;
        int visited = 0;
        List<BlockPos> representativeCutSamples = new ArrayList<>(MAX_REPRESENTATIVE_SAMPLES_PER_PACKET);
        int sampleStride = 0;

        // Process loaded non-empty chunk sections near-to-far within strict block & millisecond budgets
        while (blocksDestroyedThisTick < maxBlocksPerTick && totalBlocksDestroyed < maxTotalBlocks) {
            if ((visited & 31) == 31 && (System.nanoTime() - startNanos) >= maxTickBudgetNanos) {
                break;
            }

            // Load next section's plane-guided blocks lazily if current buffer is exhausted
            while (currentBlockInSection >= currentSectionBlocks.size()) {
                if (currentSectionCursor >= sectionQueue.size()) {
                    break;
                }
                SectionWorkItem item = sectionQueue.get(currentSectionCursor++);
                // Double-check chunk stayed loaded before voxelizing
                if (!level.hasChunk(item.chunkX(), item.chunkZ())) {
                    continue;
                }
                currentSectionBlocks.clear();
                currentBlockInSection = 0;
                geometry.voxelizeChunkSection(item.chunkX(), item.chunkZ(), item.sectionMinY(), currentSectionBlocks);
                currentWaveForward = Math.max(currentWaveForward, Math.max(geometry.getStartDistance(), item.minForward()));
                if ((System.nanoTime() - startNanos) >= maxTickBudgetNanos) {
                    break;
                }
            }

            if (currentBlockInSection >= currentSectionBlocks.size()) {
                break;
            }

            while (currentBlockInSection < currentSectionBlocks.size()
                    && blocksDestroyedThisTick < maxBlocksPerTick
                    && totalBlocksDestroyed < maxTotalBlocks) {

                if ((visited++ & 31) == 31 && (System.nanoTime() - startNanos) >= maxTickBudgetNanos) {
                    break;
                }

                long packed = currentSectionBlocks.getLong(currentBlockInSection++);
                mutablePos.set(packed);

                boolean allowDrop = blockDropsEnabled && totalDropsSpawned < maxDropEntities;
                BlockDestructionHandler.RemovalResult result = BlockDestructionHandler.trySeverBlock(
                        level, caster, mutablePos, extraProtectedBlocks, allowDrop, enforceOnlinePlayerPermission
                );

                if (result == BlockDestructionHandler.RemovalResult.REMOVED) {
                    blocksDestroyedThisTick++;
                    totalBlocksDestroyed++;
                    if (allowDrop) {
                        totalDropsSpawned++;
                    }
                    removedSet.add(packed);
                    enqueuePotentialBoundaryNeighbors(mutablePos);

                    sampleStride++;
                    if (totalRepresentativeSamplesSent + representativeCutSamples.size() < MAX_TOTAL_REPRESENTATIVE_SAMPLES
                            && representativeCutSamples.size() < MAX_REPRESENTATIVE_SAMPLES_PER_PACKET
                            && (sampleStride == 1 || sampleStride % 37 == 0)) {
                        representativeCutSamples.add(mutablePos.immutable());
                    }
                }
            }
        }

        // Budgeted boundary neighbor/fluid reconciliation
        flushBoundaryUpdates(startNanos);

        // Broadcast progress + sparse exposed face samples for 3D cross-section shimmer & debris
        if (blocksDestroyedThisTick > 0 || !representativeCutSamples.isEmpty() || ticksActive % 2 == 0) {
            totalRepresentativeSamplesSent += representativeCutSamples.size();
            sendProgressUpdate(representativeCutSamples);
        }

        // Check high-capacity safety block cap
        if (totalBlocksDestroyed >= maxTotalBlocks) {
            if (!capReachedLogged) {
                capReachedLogged = true;
                GrimoireMod.LOGGER.warn(
                        "World Severance cast {} reached safety block cap ({} blocks); flushing boundaries and terminating cleanly.",
                        castId, maxTotalBlocks
                );
            }
            if (frac >= 1.0) {
                totalEntitiesDamaged += EntityDamageHandler.damageEntitiesUpToForward(
                        level, caster, casterId, geometry, geometry.getMaxDistance(), damagedEntities
                );
            }
            finished = pendingBoundaryNeighbors.isEmpty() && frac >= 1.0;
            return;
        }

        boolean allSectionsProcessed = currentSectionCursor >= sectionQueue.size()
                && currentBlockInSection >= currentSectionBlocks.size();

        if (allSectionsProcessed && pendingBoundaryNeighbors.isEmpty() && frac >= 1.0) {
            totalEntitiesDamaged += EntityDamageHandler.damageEntitiesUpToForward(
                    level, caster, casterId, geometry, geometry.getMaxDistance(), damagedEntities
            );
            currentWaveForward = geometry.getMaxDistance();
            sendProgressUpdate(List.of());
            finished = true;
            GrimoireMod.LOGGER.info(
                    "World Severance cast {} completed in {} ticks: {} sections, {} blocks severed, {} entities executed.",
                    castId, ticksActive, sectionQueue.size(), totalBlocksDestroyed, totalEntitiesDamaged
            );
        }
    }

    private void enqueuePotentialBoundaryNeighbors(BlockPos removedPos) {
        for (Direction dir : Direction.values()) {
            int nx = removedPos.getX() + dir.getStepX();
            int ny = removedPos.getY() + dir.getStepY();
            int nz = removedPos.getZ() + dir.getStepZ();
            long nPacked = BlockPos.asLong(nx, ny, nz);
            if (!removedSet.contains(nPacked) && !geometry.intersectsBlock(nx, ny, nz)) {
                pendingBoundaryNeighbors.add(nPacked);
            }
        }
    }

    private void flushBoundaryUpdates(long startNanos) {
        if (pendingBoundaryNeighbors.isEmpty()) return;

        int updated = 0;
        var it = pendingBoundaryNeighbors.iterator();
        while (it.hasNext() && updated < MAX_BOUNDARY_UPDATES_PER_TICK) {
            if ((updated & 31) == 31 && (System.nanoTime() - startNanos) >= maxTickBudgetNanos) {
                break;
            }
            long nPacked = it.nextLong();
            it.remove();
            if (removedSet.contains(nPacked)) {
                continue;
            }
            mutableNeighbor.set(nPacked);
            BlockDestructionHandler.notifyBoundaryBlock(level, mutableNeighbor, mutableNeighbor);
            updated++;
        }
    }

    private void sendProgressUpdate(List<BlockPos> samples) {
        int[] packedXYZ = new int[samples.size() * 3];
        for (int i = 0; i < samples.size(); i++) {
            BlockPos p = samples.get(i);
            packedXYZ[i * 3] = p.getX();
            packedXYZ[i * 3 + 1] = p.getY();
            packedXYZ[i * 3 + 2] = p.getZ();
        }
        Vec3 center = geometry.getObbCenter();
        double broadcastRadius = Math.max(256.0, geometry.getMaxDistance() * 1.5);
        NetworkHandler.sendToNearby(
                level,
                center.x, center.y, center.z,
                broadcastRadius,
                new CastingPackets.S2CSeveranceProgressPacket(
                        castId,
                        (float) Math.max(visualWaveForward, currentWaveForward),
                        packedXYZ
                )
        );
    }

    /** Safely cancels this task on world unload or server shutdown. */
    public void abort() {
        finished = true;
        sectionQueue.clear();
        currentSectionBlocks.clear();
        pendingBoundaryNeighbors.clear();
        removedSet.clear();
    }
}
