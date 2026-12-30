package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.CastingManager;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Unified server-side manager for all 5 E-rank Fallen Realm dungeons and E->D Promotion Trial (v0.4.1).
 *
 * Improvements in v0.4.1:
 * - Fast incremental arena reuse / local reset via DungeonBuilder.ensureBuiltAndReset
 * - Dedicated E->D Promotion Trial entry validated server-side (>=3 distinct E-rank clears required)
 * - Strict authentic LivingDeathEvent forwarding (never treats unload/discard as Boss death!)
 * - Safe return coordinate validation (ensures chunk loaded & non-suffocating safe landing on return & disconnect recovery)
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DungeonManager {
    private static final AtomicInteger NEXT_RUN_ID = new AtomicInteger(1);
    private static final Map<ResourceKey<Level>, DungeonInstance> ACTIVE_INSTANCES = new ConcurrentHashMap<>();
    private static final Set<UUID> PENDING_DEATH_RETURN = ConcurrentHashMap.newKeySet();

    private DungeonManager() {}

    @Nullable
    public static DungeonInstance getActiveInstance(ResourceKey<Level> dimension) {
        return ACTIVE_INSTANCES.get(dimension);
    }

    public static void populateActiveState(ServerPlayer player, HunterProfile profile) {
        if (player == null || profile == null) return;
        ResourceKey<Level> dim = player.serverLevel().dimension();
        DungeonInstance inst = ACTIVE_INSTANCES.get(dim);
        if (inst != null && !inst.isTerminated()) {
            profile.setActiveDungeonState(inst.getDefinition().id(), inst.getStage().ordinal(), inst.isPromotionTrial());
            return;
        }
        DungeonDefinition def = DungeonRegistry.getByDimension(dim).orElse(null);
        if (def != null) {
            profile.setActiveDungeonState(def.id(), DungeonStage.SPAWN_READY.ordinal(), false);
        } else {
            profile.setActiveDungeonState(null, 0, false);
        }
    }

    public static boolean enterDungeon(ServerPlayer player, ResourceLocation dungeonId) {
        if (DungeonRegistry.PROMOTION_TRIAL_E_TO_D_ID.equals(dungeonId)) {
            return enterPromotionTrial(player);
        }
        DungeonDefinition def = DungeonRegistry.getById(dungeonId).orElse(null);
        if (def == null) return false;
        if (player != null && !player.isCreative()) {
            HunterProfile profile = HunterDataManager.getProfile(player);
            if (!profile.getRank().isAtLeast(def.rank())) {
                player.displayClientMessage(
                        Component.translatable("grimoire.dungeon.rank_required", def.rank().getCode())
                                .withStyle(ChatFormatting.RED),
                        false
                );
                return false;
            }
        }
        return startRun(player, def, false);
    }

    /**
     * Authoritatively enters the E -> D Promotion Trial (reusing Shattered Sky dimension).
     * Requires at least 3 DISTINCT E-rank dungeons cleared (unless in Creative testing mode).
     */
    public static boolean enterPromotionTrial(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        HunterProfile profile = HunterDataManager.getProfile(player);
        if (!player.isCreative() && !profile.isPromotionTrialDUnlocked()) {
            player.displayClientMessage(
                    Component.translatable("grimoire.promotion.need_three_dungeons",
                            profile.getDistinctClearedEDungeonCount(),
                            HunterProfile.REQUIRED_DISTINCT_E_DUNGEONS).withStyle(ChatFormatting.RED),
                    false
            );
            return false;
        }
        return startRun(player, DungeonRegistry.PROMOTION_TRIAL_E_TO_D, true);
    }

    private static boolean startRun(ServerPlayer player, DungeonDefinition def, boolean isTrial) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        MinecraftServer server = player.getServer();
        if (server == null) return false;

        ServerLevel targetLevel = server.getLevel(def.dimensionKey());
        if (targetLevel == null) {
            GrimoireMod.LOGGER.error("Dungeon dimension {} is not loaded!", def.dimensionKey().location());
            player.displayClientMessage(Component.translatable("grimoire.dungeon.dimension_missing").withStyle(ChatFormatting.RED), false);
            return false;
        }

        CastingManager.cancelCasting(player, true);

        ResourceKey<Level> currentDim = player.serverLevel().dimension();
        if (!DungeonRegistry.isDungeonDimension(currentDim)) {
            HunterDataManager.update(player, p -> p.setReturnPoint(
                    currentDim.location(),
                    player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot()
            ));
        } else {
            cleanupDungeonForPlayer(server, currentDim, player.getUUID());
        }

        DungeonInstance previous = ACTIVE_INSTANCES.remove(def.dimensionKey());
        if (previous != null) {
            previous.terminate(targetLevel);
        }
        purgeScopedDungeonEntities(targetLevel);
        boolean isAbyssal = DungeonRegistry.ABYSSAL_VEIN_ID.equals(def.id());
        if (isAbyssal) {
            // Phased multi-tick D-rank mega-dungeon: Entry Camp ready immediately, remaining 400 blocks stream per-tick!
            AbyssalVeinBuilder.prepareForEntry(targetLevel);
        } else {
            // v0.4.1 incremental arena reuse & local reset (<2ms on repeat entry!)
            DungeonBuilder.ensureBuiltAndReset(targetLevel, def);
        }

        DungeonInstance instance = new DungeonInstance(NEXT_RUN_ID.getAndIncrement(), def, player.getUUID(), isTrial);
        ACTIVE_INSTANCES.put(def.dimensionKey(), instance);

        player.fallDistance = 0.0F;
        player.clearFire();
        double spawnZ = isAbyssal ? 8.5 : 6.5;
        targetLevel.getChunkSource().addRegionTicket(
                net.minecraft.server.level.TicketType.POST_TELEPORT,
                new net.minecraft.world.level.ChunkPos(0, ((int) spawnZ) >> 4),
                3,
                player.getId()
        );
        player.teleportTo(targetLevel, 0.5, DungeonDefinition.FLOOR_Y + 1.1, spawnZ, 0.0F, 0.0F);
        player.setDeltaMovement(0.0, 0.0, 0.0);

        HunterDataManager.update(player, p -> p.completeQuest(QuestId.ENTER_E_DUNGEON));
        player.displayClientMessage(
                Component.translatable(isTrial ? "grimoire.dungeon.entered_trial" : "grimoire.dungeon.entered", def.getDisplayName())
                        .withStyle(isTrial ? ChatFormatting.AQUA : ChatFormatting.GOLD),
                false
        );
        GrimoireMod.LOGGER.info("Player {} entered {} {} (run #{})",
                player.getGameProfile().getName(), isTrial ? "Promotion Trial" : "dungeon", def.id(), instance.getRunId());
        return true;
    }

    public static boolean leaveDungeonVoluntarily(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        ResourceKey<Level> currentDim = player.serverLevel().dimension();
        if (!DungeonRegistry.isDungeonDimension(currentDim)) return false;

        CastingManager.cancelCasting(player, true);
        cleanupDungeonForPlayer(player.getServer(), currentDim, player.getUUID());
        boolean returned = teleportBackToSavedAnchor(player);
        if (returned) {
            player.displayClientMessage(
                    Component.translatable("grimoire.dungeon.left_voluntarily").withStyle(ChatFormatting.GRAY),
                    false
            );
        }
        return returned;
    }

    public static boolean returnCompletedPlayer(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        ResourceKey<Level> currentDim = player.serverLevel().dimension();
        if (DungeonRegistry.isDungeonDimension(currentDim)) {
            cleanupDungeonForPlayer(player.getServer(), currentDim, player.getUUID());
        }
        boolean returned = teleportBackToSavedAnchor(player);
        if (returned) {
            player.displayClientMessage(
                    Component.translatable("grimoire.dungeon.returned_victory").withStyle(ChatFormatting.GREEN),
                    false
            );
        }
        return returned;
    }

    /**
     * Safely returns the player to their persisted Overworld/prior anchor, loading the target chunk
     * and nudging upward if solid blocks were placed at the saved coordinates so they never suffocate.
     */
    public static boolean teleportBackToSavedAnchor(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;

        HunterProfile profile = HunterDataManager.getProfile(player);
        ServerLevel targetLevel = null;
        double x, y, z;
        float yaw, pitch;

        if (profile.hasReturnPoint()) {
            ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, profile.getReturnDimension());
            if (!DungeonRegistry.isDungeonDimension(dimKey)) {
                targetLevel = server.getLevel(dimKey);
            }
        }

        if (targetLevel != null) {
            x = profile.getReturnX();
            y = profile.getReturnY();
            z = profile.getReturnZ();
            yaw = profile.getReturnYaw();
            pitch = profile.getReturnPitch();
        } else {
            targetLevel = server.overworld();
            BlockPos spawn = targetLevel.getSharedSpawnPos();
            x = spawn.getX() + 0.5;
            y = spawn.getY() + 1.0;
            z = spawn.getZ() + 0.5;
            yaw = 0.0F;
            pitch = 0.0F;
        }

        // v0.5.0 Bug Fix #4: Full safe landing check (world border, full player AABB clearance,
        // non-hazard blocks/liquids, solid floor support, neighborhood search, reliable Overworld fallback)
        Vec3 safePos = findSafeLanding(targetLevel, x, y, z);
        if (safePos == null) {
            targetLevel = server.overworld();
            BlockPos spawn = targetLevel.getSharedSpawnPos();
            safePos = findSafeLanding(targetLevel, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5);
            if (safePos == null) {
                safePos = new Vec3(spawn.getX() + 0.5, targetLevel.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()) + 0.1, spawn.getZ() + 0.5);
            }
        }

        player.fallDistance = 0.0F;
        player.clearFire();
        player.teleportTo(targetLevel, safePos.x, safePos.y, safePos.z, yaw, pitch);
        player.setDeltaMovement(0.0, 0.0, 0.0);
        HunterDataManager.sync(player);
        return true;
    }

    @Nullable
    public static Vec3 findSafeLanding(ServerLevel level, double x, double y, double z) {
        if (level == null || !level.getWorldBorder().isWithinBounds(x, z)) {
            return null;
        }
        int baseX = (int) Math.floor(x);
        int baseY = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 3, (int) Math.floor(y)));
        int baseZ = (int) Math.floor(z);

        // First test exact coordinate, then small spiral neighborhood & vertical offset
        int[][] offsets = {
                {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {-1, 1}, {1, -1}, {-1, -1},
                {2, 0}, {-2, 0}, {0, 2}, {0, -2}
        };
        for (int[] off : offsets) {
            double cx = (off[0] == 0 && off[1] == 0) ? x : (baseX + off[0] + 0.5);
            double cz = (off[0] == 0 && off[1] == 0) ? z : (baseZ + off[1] + 0.5);
            if (!level.getWorldBorder().isWithinBounds(cx, cz)) continue;
            BlockPos col = BlockPos.containing(cx, baseY, cz);
            level.getChunk(col);

            for (int dy = 0; dy <= 5; dy++) {
                if (isSafePlayerSpot(level, cx, baseY + dy, cz)) {
                    return new Vec3(cx, baseY + dy + 0.05, cz);
                }
            }
            for (int dy = -1; dy >= -2; dy--) {
                if (isSafePlayerSpot(level, cx, baseY + dy, cz)) {
                    return new Vec3(cx, baseY + dy + 0.05, cz);
                }
            }
        }
        return null;
    }

    private static boolean isSafePlayerSpot(ServerLevel level, double x, int feetY, double z) {
        if (feetY <= level.getMinBuildHeight() + 1 || feetY >= level.getMaxBuildHeight() - 2) {
            return false;
        }
        BlockPos feet = BlockPos.containing(x, feetY, z);
        BlockPos head = feet.above();
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(head);
        if (isHazard(feetState) || isHazard(headState)) {
            return false;
        }
        AABB playerBox = new AABB(x - 0.30, feetY + 0.01, z - 0.30, x + 0.30, feetY + 1.80, z + 0.30);
        if (!level.noCollision(null, playerBox)) {
            return false;
        }
        // Require solid non-hazard ground support (or safe water) within 2 blocks below feet
        for (int down = 1; down <= 2; down++) {
            BlockPos below = feet.below(down);
            BlockState st = level.getBlockState(below);
            if (isHazard(st)) return false;
            if (!st.getCollisionShape(level, below).isEmpty() || st.getFluidState().is(Fluids.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHazard(BlockState st) {
        return st.getFluidState().is(Fluids.LAVA)
                || st.getFluidState().is(Fluids.FLOWING_LAVA)
                || st.is(Blocks.FIRE)
                || st.is(Blocks.SOUL_FIRE)
                || st.is(Blocks.MAGMA_BLOCK)
                || st.is(Blocks.CACTUS)
                || st.is(Blocks.SWEET_BERRY_BUSH)
                || st.is(Blocks.WITHER_ROSE);
    }

    private static void cleanupDungeonForPlayer(@Nullable MinecraftServer server, ResourceKey<Level> dim, UUID playerId) {
        DungeonInstance inst = ACTIVE_INSTANCES.get(dim);
        if (inst != null && inst.getOwnerId().equals(playerId)) {
            ACTIVE_INSTANCES.remove(dim);
            ServerLevel lvl = server != null ? server.getLevel(dim) : null;
            inst.terminate(lvl);
        }
    }

    private static void purgeScopedDungeonEntities(ServerLevel level) {
        AABB arenaBox = new AABB(-80, 0, -16, 80, 140, 520);
        List<Entity> toDiscard = new java.util.ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, arenaBox, ent -> !(ent instanceof ServerPlayer))) {
            if (e.getPersistentData().getBoolean(DungeonInstance.TAG_DUNGEON_ENTITY)
                    || e instanceof Projectile
                    || e instanceof ItemEntity
                    || e instanceof ExperienceOrb) {
                toDiscard.add(e);
            }
        }
        for (Entity e : toDiscard) {
            if (!e.isRemoved()) e.discard();
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null || ACTIVE_INSTANCES.isEmpty()) return;

        for (var entry : ACTIVE_INSTANCES.entrySet()) {
            ResourceKey<Level> dim = entry.getKey();
            DungeonInstance inst = entry.getValue();
            if (inst.isTerminated()) {
                ACTIVE_INSTANCES.remove(dim, inst);
                continue;
            }
            ServerLevel level = server.getLevel(dim);
            if (level == null) continue;
            if (DungeonRegistry.ABYSSAL_VEIN_DIM.equals(dim) && !AbyssalVeinBuilder.isFullyBuilt(level)) {
                AbyssalVeinBuilder.tickPhasedBuild(level);
            }
            ServerPlayer owner = resolveOwner(level, inst.getOwnerId());
            if (owner != null && owner.serverLevel().dimension().equals(dim)) {
                inst.tick(level, owner);
            }
        }
    }

    @Nullable
    private static ServerPlayer resolveOwner(ServerLevel level, UUID ownerId) {
        ServerPlayer listed = level.getServer().getPlayerList().getPlayer(ownerId);
        if (listed != null) return listed;
        var inLevel = level.getPlayerByUUID(ownerId);
        return inLevel instanceof ServerPlayer sp ? sp : null;
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        ResourceKey<Level> dim = level.dimension();
        if (!DungeonRegistry.isDungeonDimension(dim)) return;

        if (entity instanceof ServerPlayer player) {
            DungeonInstance inst = ACTIVE_INSTANCES.get(dim);
            ResourceLocation failId = inst != null ? inst.getDefinition().id()
                    : DungeonRegistry.getByDimension(dim).map(DungeonDefinition::id).orElse(null);
            Component failName = inst != null ? inst.getDefinition().getDisplayName()
                    : DungeonRegistry.getByDimension(dim).map(DungeonDefinition::getDisplayName).orElse(Component.literal("Dungeon"));

            if (failId != null) {
                HunterDataManager.update(player, p -> p.recordDungeonFailure(failId));
                player.displayClientMessage(
                        Component.translatable("grimoire.dungeon.failed_death", failName).withStyle(ChatFormatting.RED),
                        false
                );
            }
            cleanupDungeonForPlayer(level.getServer(), dim, player.getUUID());
            PENDING_DEATH_RETURN.add(player.getUUID());
            return;
        }

        // Authentic LivingDeathEvent forwarding for dungeon monsters & Bosses!
        DungeonInstance inst = ACTIVE_INSTANCES.get(dim);
        if (inst != null) {
            ServerPlayer owner = resolveOwner(level, inst.getOwnerId());
            inst.onAuthenticEntityDeath(level, entity, owner);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean diedInDungeon = PENDING_DEATH_RETURN.remove(player.getUUID());
        if (diedInDungeon && DungeonRegistry.isDungeonDimension(player.serverLevel().dimension())) {
            teleportBackToSavedAnchor(player);
        } else if (diedInDungeon) {
            HunterDataManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceKey<Level> dim = player.serverLevel().dimension();
        if (DungeonRegistry.isDungeonDimension(dim)) {
            cleanupDungeonForPlayer(player.getServer(), dim, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceKey<Level> dim = player.serverLevel().dimension();
        if (DungeonRegistry.isDungeonDimension(dim) && !ACTIVE_INSTANCES.containsKey(dim)) {
            // v0.5.0 Bug Fix #4: Recover safely WITHOUT wiping vanilla or third-party mod potion effects!
            CastingManager.removeSlowdown(player);
            teleportBackToSavedAnchor(player);
            player.displayClientMessage(Component.translatable("grimoire.dungeon.recovered_disconnect").withStyle(ChatFormatting.GRAY), false);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!ServerConfig.protectDungeonStructures()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!DungeonRegistry.isDungeonDimension(level.dimension())) return;

        // Allow mining real Grimoire crystal ore veins inside Abyssal Vein with anti-reset-exploit tracking!
        if (DungeonRegistry.ABYSSAL_VEIN_DIM.equals(level.dimension())
                && ModBlocks.isMineableDungeonOre(event.getState().getBlock())) {
            DungeonArenaSavedData.get(level).markOreMined(event.getPos().asLong());
            return;
        }

        if (event.getPlayer() != null && event.getPlayer().isCreative()) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!ServerConfig.protectDungeonStructures()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!DungeonRegistry.isDungeonDimension(level.dimension())) return;
        if (event.getEntity() instanceof ServerPlayer p && p.isCreative()) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!ServerConfig.protectDungeonStructures()) return;
        if (event.getLevel() instanceof ServerLevel level && DungeonRegistry.isDungeonDimension(level.dimension())) {
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        MinecraftServer server = event.getServer();
        for (var entry : ACTIVE_INSTANCES.entrySet()) {
            ServerLevel lvl = server != null ? server.getLevel(entry.getKey()) : null;
            entry.getValue().terminate(lvl);
        }
        ACTIVE_INSTANCES.clear();
        PENDING_DEATH_RETURN.clear();
    }
}
