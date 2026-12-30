package com.grimoire.world;

import com.grimoire.config.ServerConfig;
import com.grimoire.registry.ModBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Authoritative server-side block protection and terrain removal handler for World Severance.
 *
 * Enforces:
 * - No forced chunk loading
 * - Protection of bedrock, barriers, portals, command/structure blocks, negative-hardness blocks,
 *   #grimoire:severance_protected tag, config extraProtectedBlocks, and BlockEntities (by default)
 * - Vanilla spawn protection & player interaction checks
 * - Forge BlockEvent.BreakEvent cancellation checks for claim/protection compatibility
 * - Proper restoration of waterlogged fluids instead of deleting water/lava sources
 * - Optional strictly capped block drops (disabled by default)
 */
public final class BlockDestructionHandler {
    private BlockDestructionHandler() {}

    public enum RemovalResult {
        SKIPPED_UNLOADED,
        SKIPPED_EMPTY_OR_FLUID,
        SKIPPED_PROTECTED,
        REMOVED
    }

    /**
     * Parses configured extra protected block IDs into a fast lookup set for the duration of a task.
     */
    public static Set<ResourceLocation> resolveExtraProtectedBlocks() {
        List<? extends String> configured = ServerConfig.extraProtectedBlocks();
        if (configured.isEmpty()) {
            return Set.of();
        }
        Set<ResourceLocation> set = new HashSet<>(configured.size());
        for (String id : configured) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null) {
                set.add(rl);
            }
        }
        return set;
    }

    /**
     * Evaluates protection rules and removes a single block if permitted.
     * Must ONLY be called on the server thread.
     *
     * @param level                target ServerLevel
     * @param caster               optional ServerPlayer caster (may be null if disconnected after release)
     * @param pos                  target block position
     * @param extraProtectedBlocks pre-parsed config block IDs
     * @param allowDropThisBlock   whether this specific block is permitted to drop items within the drop budget
     */
    public static RemovalResult trySeverBlock(
            ServerLevel level,
            @Nullable ServerPlayer caster,
            BlockPos pos,
            Set<ResourceLocation> extraProtectedBlocks,
            boolean allowDropThisBlock
    ) {
        return trySeverBlock(level, caster, pos, extraProtectedBlocks, allowDropThisBlock, true);
    }

    public static RemovalResult trySeverBlock(
            ServerLevel level,
            @Nullable ServerPlayer caster,
            BlockPos pos,
            Set<ResourceLocation> extraProtectedBlocks,
            boolean allowDropThisBlock,
            boolean enforceOnlinePlayerPermission
    ) {
        // Never force-load unloaded chunks
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || !level.isInWorldBounds(pos)) {
            return RemovalResult.SKIPPED_UNLOADED;
        }

        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return RemovalResult.SKIPPED_EMPTY_OR_FLUID;
        }

        // Preserve pure fluid blocks (water, lava, modded LiquidBlock) so they flow naturally into the severed chasm
        if (state.getBlock() == Blocks.WATER
                || state.getBlock() == Blocks.LAVA
                || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
            return RemovalResult.SKIPPED_EMPTY_OR_FLUID;
        }

        if (isProtectedBlock(level, pos, state, extraProtectedBlocks)) {
            return RemovalResult.SKIPPED_PROTECTED;
        }

        // Check server-side permission / spawn protection / Forge BreakEvent
        if (enforceOnlinePlayerPermission) {
            if (caster == null || caster.isRemoved() || caster.serverLevel() != level || !caster.mayBuild()) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
            if (!level.mayInteract(caster, pos)) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
            if (level.getServer().isUnderSpawnProtection(level, pos, caster)) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
            BlockEvent.BreakEvent breakEvent = new BlockEvent.BreakEvent(level, pos, state, caster);
            if (MinecraftForge.EVENT_BUS.post(breakEvent)) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
        } else if (caster != null && !caster.isRemoved()) {
            if (!level.mayInteract(caster, pos)) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
            BlockEvent.BreakEvent breakEvent = new BlockEvent.BreakEvent(level, pos, state, caster);
            if (MinecraftForge.EVENT_BUS.post(breakEvent)) {
                return RemovalResult.SKIPPED_PROTECTED;
            }
        }

        // Preserve embedded fluid for waterlogged blocks (kelp, seagrass, waterlogged slabs/stairs, etc.)
        FluidState fluidState = state.getFluidState();
        BlockState replacement = fluidState.isEmpty() ? Blocks.AIR.defaultBlockState() : fluidState.createLegacyBlock();

        if (allowDropThisBlock && caster != null && !caster.isCreative()) {
            Block.dropResources(state, level, pos, null, caster, caster.getMainHandItem());
        }

        // Use UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE (2 | 16 = 18) during bulk cut to avoid O(N^2) neighbor storms,
        // while still syncing cleanly to clients and updating chunk lighting.
        // Boundary neighbor/fluid updates are triggered cleanly with a controlled budget by SeveranceTask.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (level.setBlock(pos, replacement, flags)) {
            if (!fluidState.isEmpty()) {
                level.scheduleTick(pos, fluidState.getType(), fluidState.getType().getTickDelay(level));
            }
            return RemovalResult.REMOVED;
        }

        return RemovalResult.SKIPPED_PROTECTED;
    }

    public static boolean isProtectedBlock(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            Set<ResourceLocation> extraProtectedBlocks
    ) {
        // Negative hardness denotes unbreakable technical blocks (bedrock, barriers, end portal frames, etc.)
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return true;
        }

        // Protected by datapack tag #grimoire:severance_protected
        if (state.is(ModBlockTags.SEVERANCE_PROTECTED)) {
            return true;
        }

        // Protected by BlockEntity rule (containers, furnaces, beacons, modded tile entities)
        if (ServerConfig.protectBlockEntities() && (state.hasBlockEntity() || level.getBlockEntity(pos) != null)) {
            return true;
        }

        // Protected by extra server config list
        if (!extraProtectedBlocks.isEmpty()) {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if (key != null && extraProtectedBlocks.contains(key)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Triggers controlled shape, neighbor, and fluid updates on a surviving boundary block adjacent to the cut
     * so fluids can spill into the canyon, sand/gravel can settle, and severed multi-blocks reconcile cleanly
     * without triggering O(N^2) interior update storms.
     */
    public static void notifyBoundaryBlock(ServerLevel level, BlockPos neighborPos, BlockPos ignoredRemovedHint) {
        if (!level.hasChunk(neighborPos.getX() >> 4, neighborPos.getZ() >> 4) || !level.isInWorldBounds(neighborPos)) {
            return;
        }
        BlockState currentState = level.getBlockState(neighborPos);
        if (currentState.isAir()) {
            return;
        }

        FluidState fluid = currentState.getFluidState();
        if (!fluid.isEmpty()) {
            level.scheduleTick(neighborPos, fluid.getType(), Math.max(1, fluid.getType().getTickDelay(level)));
        }

        BlockState workingState = currentState;
        BlockPos.MutableBlockPos adjPos = new BlockPos.MutableBlockPos();
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            adjPos.setWithOffset(neighborPos, dir);
            if (!level.hasChunk(adjPos.getX() >> 4, adjPos.getZ() >> 4)) continue;
            BlockState adjState = level.getBlockState(adjPos);
            if (adjState.isAir() || !adjState.getFluidState().isEmpty()) {
                workingState = workingState.updateShape(dir, adjState, level, neighborPos, adjPos);
            }
        }

        if (workingState != currentState) {
            Block.updateOrDestroy(currentState, workingState, level, neighborPos, Block.UPDATE_CLIENTS);
        } else {
            currentState.neighborChanged(level, neighborPos, Blocks.AIR, neighborPos, false);
        }
    }
}
