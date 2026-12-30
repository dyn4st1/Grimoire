package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import com.grimoire.entity.HeartOfTheVeinEntity;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModEntities;
import com.grimoire.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.grimoire.dungeon.DungeonDefinition.*;

/**
 * Runtime controller for one active single-player dungeon or E->D Promotion Trial run (v0.5.0).
 *
 * Key v0.5.0 Bug Fix #2:
 * - Tracks every wave mob's MobSpec, spawn coordinates, missingTicks, and recoveryAttempts in `activeWaveEntries`.
 * - Strictly distinguishes genuine LivingDeathEvent deaths, temporarily unloaded chunks, Peaceful difficulty,
 *   and abnormal removal — NEVER counts missing/discarded entities as kills and NEVER softlocks a wave!
 */
public final class DungeonInstance {
    public static final String TAG_DUNGEON_ENTITY = "grimoire_dungeon_entity";
    public static final String TAG_RUN_ID = "grimoire_dungeon_run_id";

    private static final class WaveMobEntry {
        final DungeonDefinition.MobSpec spec;
        final double spawnX, spawnY, spawnZ;
        int missingTicks = 0;
        int recoveryAttempts = 0;

        WaveMobEntry(DungeonDefinition.MobSpec spec, double spawnX, double spawnY, double spawnZ) {
            this.spec = spec;
            this.spawnX = spawnX;
            this.spawnY = spawnY;
            this.spawnZ = spawnZ;
        }
    }

    private final int runId;
    private final DungeonDefinition definition;
    private final UUID ownerId;
    private final boolean promotionTrial;
    private final boolean abyssalVein;
    private final ServerBossEvent bossBar;

    private DungeonStage stage = DungeonStage.SPAWN_READY;
    private final Map<UUID, WaveMobEntry> activeWaveEntries = new HashMap<>();
    @Nullable
    private UUID bossEntityId = null;

    // Abyssal Vein Zone 4 (Gravity Anomaly Zone) sub-stage & environmental gravity pulse state
    private boolean gravityEliteSpawned = false;
    private boolean gravityEliteCleared = false;
    private int gravityPulseCooldown = 110;
    private boolean nextGravityPulseLowG = true;

    private int bossMechanicCooldown = 85;
    private int bossTelegraphTicks = 0;
    private int bossMissingTicks = 0;
    private int peacefulWarnCooldown = 0;
    private boolean bossHalfHpUsed = false;
    private int returnPadGraceTicks = 0;
    private boolean terminated = false;

    public DungeonInstance(int runId, DungeonDefinition definition, UUID ownerId, boolean promotionTrial) {
        this.runId = runId;
        this.definition = definition;
        this.ownerId = ownerId;
        this.promotionTrial = promotionTrial;
        this.abyssalVein = DungeonRegistry.ABYSSAL_VEIN_ID.equals(definition.id());
        this.bossBar = new ServerBossEvent(
                definition.getBossDisplayName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                definition.bossBarColor(),
                BossEvent.BossBarOverlay.NOTCHED_10
        );
        this.bossBar.setVisible(false);
    }

    public int getRunId() { return runId; }
    public DungeonDefinition getDefinition() { return definition; }
    public UUID getOwnerId() { return ownerId; }
    public boolean isPromotionTrial() { return promotionTrial; }
    public DungeonStage getStage() { return stage; }
    public boolean isTerminated() { return terminated; }
    @Nullable public UUID getBossEntityId() { return bossEntityId; }
    public Set<UUID> getActiveWaveEntities() { return activeWaveEntries.keySet(); }

    public void tick(ServerLevel level, ServerPlayer player) {
        if (terminated || player == null || !player.isAlive()) {
            return;
        }

        // Void-fall anchor rescue (protects Shattered Sky bridges & Abyssal Vein Crystalbone Gorge/Gravity Zone!)
        double rescueFloor = abyssalVein ? (AbyssalVeinBuilder.MIN_Y + 6.0) : (FLOOR_Y - 14.0);
        if (player.getY() < rescueFloor) {
            double safeZ;
            if (abyssalVein) {
                safeZ = switch (stage) {
                    case SPAWN_READY -> 8.5;
                    case STAGE_1 -> 54.5;
                    case STAGE_2 -> 136.5;
                    case BOSS -> gravityEliteCleared ? 326.5 : 240.5;
                    case COMPLETED -> AbyssalVeinBuilder.RETURN_ALTAR_Z - 4.0;
                };
            } else {
                safeZ = switch (stage) {
                    case SPAWN_READY -> 6.5;
                    case STAGE_1 -> 20.5;
                    case STAGE_2 -> 49.5;
                    case BOSS -> 78.5;
                    case COMPLETED -> 106.5;
                };
            }
            player.teleportTo(level, 0.5, FLOOR_Y + 1.1, safeZ, 0.0F, 0.0F);
            player.fallDistance = 0.0F;
            player.displayClientMessage(Component.translatable("grimoire.dungeon.void_rescue").withStyle(ChatFormatting.AQUA), true);
            return;
        }

        double pz = player.getZ();

        // Environmental Gravity Anomaly pulses inside Abyssal Vein Zone 4 (Z = 235..320)
        if (abyssalVein && pz >= 235.0 && pz <= 320.0) {
            tickAbyssalGravityEnvironment(level, player);
        }

        double stage1Trig = abyssalVein ? 48.0 : (ZONE_A_END_Z - 0.5);
        double stage2Trig = abyssalVein ? (AbyssalVeinBuilder.GATE_1_Z + 2.0) : (GATE_1_Z + 0.5);
        double bossTrig = abyssalVein ? AbyssalVeinBuilder.BOSS_TRIGGER_Z : (GATE_2_Z + 0.5);
        int altarZ = abyssalVein ? AbyssalVeinBuilder.RETURN_ALTAR_Z : RETURN_ALTAR_Z;

        if (stage == DungeonStage.SPAWN_READY && pz >= stage1Trig) {
            startStage1(level, player);
        } else if (stage == DungeonStage.STAGE_1) {
            tickWaveIntegrity(level, player);
            if (activeWaveEntries.isEmpty()) {
                clearStage1(level, player);
            }
        } else if (stage == DungeonStage.STAGE_2) {
            if (activeWaveEntries.isEmpty() && pz >= stage2Trig) {
                spawnStage2Wave(level, player);
            } else if (!activeWaveEntries.isEmpty()) {
                tickWaveIntegrity(level, player);
                if (activeWaveEntries.isEmpty()) {
                    clearStage2(level, player);
                }
            }
        } else if (stage == DungeonStage.BOSS) {
            if (abyssalVein && !gravityEliteCleared) {
                if (!gravityEliteSpawned && pz >= AbyssalVeinBuilder.GATE_2_Z + 6.0) {
                    spawnAbyssalGravityEliteWave(level, player);
                } else if (gravityEliteSpawned) {
                    tickWaveIntegrity(level, player);
                    if (activeWaveEntries.isEmpty()) {
                        clearAbyssalGravityEliteWave(level, player);
                    }
                }
            } else if (bossEntityId == null && pz >= bossTrig) {
                spawnBoss(level, player);
            } else if (bossEntityId != null) {
                tickBossEncounter(level, player);
            }
        } else if (stage == DungeonStage.COMPLETED) {
            if (returnPadGraceTicks > 0) {
                returnPadGraceTicks--;
            } else {
                double dx = player.getX() - 0.5;
                double dz = player.getZ() - (altarZ + 0.5);
                if (dx * dx + dz * dz <= 4.5 && Math.abs(player.getY() - (FLOOR_Y + 1.0)) < 2.5) {
                    DungeonManager.returnCompletedPlayer(player);
                }
            }
        }
    }

    /**
     * v0.5.0 Bug Fix #2: Distinguishes genuine death, unloaded chunks, Peaceful mode, and abnormal removal.
     * NEVER falsely counts missing entities as dead; safely respawns abnormally vanished wave mobs so
     * stages NEVER permanently deadlock!
     */
    private void tickWaveIntegrity(ServerLevel level, ServerPlayer player) {
        if (activeWaveEntries.isEmpty()) return;
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            if (peacefulWarnCooldown <= 0) {
                player.displayClientMessage(Component.translatable("grimoire.dungeon.peaceful_warning")
                        .withStyle(ChatFormatting.YELLOW), true);
                peacefulWarnCooldown = 80;
            } else {
                peacefulWarnCooldown--;
            }
            return;
        }

        List<UUID> toRemove = new ArrayList<>();
        Map<UUID, WaveMobEntry> replacements = new HashMap<>();

        for (var e : activeWaveEntries.entrySet()) {
            UUID id = e.getKey();
            WaveMobEntry entry = e.getValue();
            Entity ent = level.getEntity(id);

            if (ent instanceof LivingEntity living && living.isAlive() && !living.isDeadOrDying()) {
                entry.missingTicks = 0;
                continue;
            }
            if (ent instanceof LivingEntity living && living.isDeadOrDying()) {
                // Waiting for normal LivingDeathEvent completion
                continue;
            }

            // Entity is absent from level: check if chunk is loaded first!
            BlockPos spawnPos = BlockPos.containing(entry.spawnX, entry.spawnY, entry.spawnZ);
            if (!level.isLoaded(spawnPos)) {
                // Chunk temporarily unloaded -> NEVER count as dead!
                continue;
            }

            entry.missingTicks++;
            if (entry.missingTicks >= 40) {
                toRemove.add(id);
                if (entry.recoveryAttempts < 3) {
                    entry.recoveryAttempts++;
                    entry.missingTicks = 0;
                    Mob respawned = spawnSingleWaveMob(level, entry.spec, entry.spawnX, entry.spawnY, entry.spawnZ);
                    if (respawned != null) {
                        GrimoireMod.LOGGER.warn("Wave mob {} vanished abnormally in {}; respawned attempt #{}.",
                                id, definition.id(), entry.recoveryAttempts);
                        replacements.put(respawned.getUUID(), entry);
                    } else {
                        GrimoireMod.LOGGER.error("Failed to respawn vanished wave mob {} in {} (attempt #{}); releasing slot to avoid softlock.",
                                id, definition.id(), entry.recoveryAttempts);
                    }
                } else {
                    GrimoireMod.LOGGER.error("Wave mob {} could not stay spawned after 3 recovery attempts in {}; releasing slot safely.",
                            id, definition.id());
                    player.displayClientMessage(Component.translatable("grimoire.dungeon.wave_recovered")
                            .withStyle(ChatFormatting.GRAY), true);
                }
            }
        }

        for (UUID dead : toRemove) activeWaveEntries.remove(dead);
        activeWaveEntries.putAll(replacements);
    }

    /**
     * Authoritative death hook invoked strictly from Forge's LivingDeathEvent.
     * Verifies the entity is genuinely dying (NOT unloaded or abnormally discarded!).
     */
    public void onAuthenticEntityDeath(ServerLevel level, LivingEntity deadEntity, @Nullable ServerPlayer owner) {
        if (terminated || deadEntity == null) return;
        UUID id = deadEntity.getUUID();

        if (activeWaveEntries.remove(id) != null && owner != null && owner.isAlive()) {
            if (stage == DungeonStage.STAGE_1 && activeWaveEntries.isEmpty()) {
                clearStage1(level, owner);
            } else if (stage == DungeonStage.STAGE_2 && activeWaveEntries.isEmpty()) {
                clearStage2(level, owner);
            } else if (stage == DungeonStage.BOSS && abyssalVein && gravityEliteSpawned
                    && !gravityEliteCleared && activeWaveEntries.isEmpty()) {
                clearAbyssalGravityEliteWave(level, owner);
            }
        }
        if (bossEntityId != null && bossEntityId.equals(id)) {
            onBossDefeatedAuthentically(level, owner, id);
        }
    }

    public void startStage1(ServerLevel level, ServerPlayer player) {
        if (stage != DungeonStage.SPAWN_READY) return;
        stage = DungeonStage.STAGE_1;
        spawnWave(level, definition.stage1Wave(), abyssalVein ? 86.0 : 30.0);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.enter_stage1").withStyle(ChatFormatting.GOLD), true);
        HunterDataManager.sync(player);
    }

    private void clearStage1(ServerLevel level, ServerPlayer player) {
        stage = DungeonStage.STAGE_2;
        if (abyssalVein) AbyssalVeinBuilder.openGate(level, AbyssalVeinBuilder.GATE_1_Z);
        else DungeonBuilder.openGate(level, definition, GATE_1_Z);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.stage1_cleared").withStyle(ChatFormatting.GREEN), true);
        HunterDataManager.sync(player);
    }

    public void spawnStage2Wave(ServerLevel level, ServerPlayer player) {
        if (stage != DungeonStage.STAGE_2 || !activeWaveEntries.isEmpty()) return;
        spawnWave(level, definition.stage2Wave(), abyssalVein ? 180.0 : 60.0);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.enter_stage2").withStyle(ChatFormatting.GOLD), true);
    }

    private void clearStage2(ServerLevel level, ServerPlayer player) {
        stage = DungeonStage.BOSS;
        if (abyssalVein) AbyssalVeinBuilder.openGate(level, AbyssalVeinBuilder.GATE_2_Z);
        else DungeonBuilder.openGate(level, definition, GATE_2_Z);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.stage2_cleared").withStyle(ChatFormatting.AQUA), true);
        HunterDataManager.sync(player);
    }

    public boolean isGravityEliteCleared() {
        return !abyssalVein || gravityEliteCleared;
    }

    private void spawnAbyssalGravityEliteWave(ServerLevel level, ServerPlayer player) {
        gravityEliteSpawned = true;
        List<DungeonDefinition.MobSpec> eliteWave = List.of(
                new DungeonDefinition.MobSpec(ModEntities.GRAVITY_WARDEN::get, "entity.grimoire.gravity_warden", 56.0, 8.5, null, null, 2),
                new DungeonDefinition.MobSpec(ModEntities.ARCANITE_SHARDCASTER::get, "entity.grimoire.arcanite_shardcaster", 32.0, 5.2, null, null, 2)
        );
        spawnWave(level, eliteWave, 278.0);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.abyssal.gravity_zone_wave")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
    }

    private void clearAbyssalGravityEliteWave(ServerLevel level, ServerPlayer player) {
        gravityEliteCleared = true;
        AbyssalVeinBuilder.openGate(level, AbyssalVeinBuilder.GATE_3_Z);
        player.displayClientMessage(Component.translatable("grimoire.dungeon.abyssal.forge_unlocked")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        HunterDataManager.sync(player);
    }

    private void tickAbyssalGravityEnvironment(ServerLevel level, ServerPlayer player) {
        if (--gravityPulseCooldown > 0) return;
        gravityPulseCooldown = 140;
        if (nextGravityPulseLowG) {
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, 70, 1, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 70, 0, false, false));
            player.displayClientMessage(Component.translatable("grimoire.dungeon.abyssal.low_gravity")
                    .withStyle(ChatFormatting.AQUA), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.SPATIAL_HUM.get(), SoundSource.AMBIENT, 0.7F, 1.35F);
        } else {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 0, false, false));
            player.push(0.0, -0.22, 0.0);
            player.hurtMarked = true;
            player.displayClientMessage(Component.translatable("grimoire.dungeon.abyssal.heavy_gravity")
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.SPATIAL_HUM.get(), SoundSource.AMBIENT, 0.75F, 0.65F);
        }
        nextGravityPulseLowG = !nextGravityPulseLowG;
    }

    public void spawnBoss(ServerLevel level, ServerPlayer player) {
        if (bossEntityId != null) return;
        DungeonDefinition.BossSpec spec = definition.bossSpec();
        Mob boss = spec.entityType().get().create(level);
        if (boss == null) return;

        double hp = Math.max(20.0, spec.maxHealth() * ServerConfig.dungeonBossHealthScale());
        configureAttribute(boss, Attributes.MAX_HEALTH, hp);
        configureAttribute(boss, Attributes.ATTACK_DAMAGE, spec.attackDamage());
        if (spec.movementSpeedBonus() != 0.0) {
            AttributeInstance spd = boss.getAttribute(Attributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(spd.getBaseValue() + spec.movementSpeedBonus());
        }
        boss.setHealth((float) hp);
        boss.setCustomName(Component.translatable(spec.nameKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        boss.setCustomNameVisible(true);
        boss.setPersistenceRequired();
        equipMob(boss, spec.mainHandItem(), spec.helmetItem(), spec.chestplateItem());
        tagDungeonEntity(boss);

        double bossZ = abyssalVein ? (AbyssalVeinBuilder.BOSS_CENTER_Z + 0.5) : 92.5;
        boss.setPos(0.5, FLOOR_Y + 1.05, bossZ);
        boss.setYRot(180.0F);
        level.getChunk(new BlockPos(0, FLOOR_Y + 1, (int) bossZ));
        level.addFreshEntity(boss);

        if (boss instanceof HeartOfTheVeinEntity heartBoss) {
            heartBoss.spawnResonancePillars(level, runId);
            player.displayClientMessage(Component.translatable("grimoire.boss.heart_vein.phase1_hint")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }

        bossEntityId = boss.getUUID();
        bossMechanicCooldown = 80;
        bossTelegraphTicks = 0;
        bossMissingTicks = 0;
        bossHalfHpUsed = false;

        bossBar.removeAllPlayers();
        bossBar.addPlayer(player);
        bossBar.setProgress(1.0F);
        bossBar.setVisible(true);

        level.playSound(null, 0.5, FLOOR_Y + 2.0, bossZ, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.65F, 1.25F);
        player.displayClientMessage(
                Component.translatable("grimoire.dungeon.boss_appeared", definition.getBossDisplayName())
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                false
        );
        HunterDataManager.sync(player);
    }

    private void tickBossEncounter(ServerLevel level, ServerPlayer player) {
        Entity ent = level.getEntity(bossEntityId);
        // v0.4.1 BUG FIX: NEVER treat a missing/unloaded/discarded entity as a Boss victory!
        if (!(ent instanceof Mob boss)) {
            int checkZ = abyssalVein ? AbyssalVeinBuilder.BOSS_CENTER_Z : 92;
            if (level.isLoaded(new BlockPos(0, FLOOR_Y, checkZ))) {
                bossMissingTicks++;
                if (bossMissingTicks > 40) {
                    GrimoireMod.LOGGER.warn("Boss entity {} vanished abnormally without dying in {}; restoring Boss encounter.",
                            bossEntityId, definition.id());
                    bossEntityId = null;
                    bossMissingTicks = 0;
                    spawnBoss(level, player);
                }
            }
            return;
        }
        bossMissingTicks = 0;

        if (!boss.isAlive() || boss.isDeadOrDying()) {
            // Wait for LivingDeathEvent; do not skip death validation
            return;
        }

        if (!bossBar.getPlayers().contains(player)) {
            bossBar.addPlayer(player);
        }
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, boss.getHealth() / boss.getMaxHealth())));

        // Heart of the Vein manages its own 2-phase Resonance Pillar & Gravity/Seismic/Barrage/Bind AI!
        if (boss instanceof HeartOfTheVeinEntity heartBoss) {
            if (heartBoss.getBossPhase() == HeartOfTheVeinEntity.PHASE_1_SHIELDED) {
                bossBar.setName(Component.translatable("grimoire.boss.heart_vein.bar_phase1",
                        heartBoss.getActivePillarCount()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            } else {
                bossBar.setName(Component.translatable("grimoire.boss.heart_vein.bar_phase2")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
            return;
        }

        // Two-phase telegraphed special attack (1.0s clear warning -> dodgeable strike)
        if (bossTelegraphTicks > 0) {
            bossTelegraphTicks--;
            if (bossTelegraphTicks == 0) {
                executeBossMechanic(level, boss, player, definition.bossSpec().mechanic());
            }
            return;
        }

        if (--bossMechanicCooldown <= 0) {
            double distSq = boss.distanceToSqr(player);
            if (distSq <= 20.0 * 20.0) {
                bossTelegraphTicks = 20; // 1.0s clear warning window to dodge with Flash Step or block with Stone Aegis!
                bossMechanicCooldown = promotionTrial ? 85 : 115;
                boss.addEffect(new MobEffectInstance(MobEffects.GLOWING, 24, 0, false, false));
                level.playSound(null, boss.getX(), boss.getY() + 1.5, boss.getZ(),
                        ModSounds.BOSS_WARNING.get(), SoundSource.HOSTILE, 0.95F, 1.0F);
                player.displayClientMessage(
                        Component.translatable("grimoire.dungeon.boss_telegraph", definition.getBossDisplayName())
                                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        true
                );
            } else {
                bossMechanicCooldown = 20;
            }
        }
    }

    private void executeBossMechanic(ServerLevel level, Mob boss, ServerPlayer player, BossMechanic mechanic) {
        double distSq = boss.distanceToSqr(player);
        Vec3 away = player.position().subtract(boss.position());
        Vec3 horiz = new Vec3(away.x, 0.0, away.z);
        horiz = horiz.lengthSqr() > 1.0e-4 ? horiz.normalize() : new Vec3(0.0, 0.0, -1.0);

        // Mid-HP summon for Promotion Trial Arbiter (fair 2 frail guards once at <= 55% HP)
        if (promotionTrial && !bossHalfHpUsed && boss.getHealth() <= boss.getMaxHealth() * 0.55F) {
            bossHalfHpUsed = true;
            for (int side = -1; side <= 1; side += 2) {
                Mob guard = ModEntities.THUNDER_WRAITH.get().create(level);
                if (guard != null) {
                    configureAttribute(guard, Attributes.MAX_HEALTH, 14.0);
                    guard.setHealth(14.0F);
                    guard.setCustomName(Component.translatable("grimoire.mob.trial_marksman"));
                    tagDungeonEntity(guard);
                    guard.setPos(boss.getX() + side * 2.5, boss.getY(), boss.getZ() - 1.5);
                    level.addFreshEntity(guard);
                }
            }
        }

        switch (mechanic) {
            case ROOT_SNARE -> {
                if (distSq <= 6.5 * 6.5) {
                    player.hurt(level.damageSources().mobAttack(boss), 3.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 1));
                    level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.VINE_BREAK, SoundSource.HOSTILE, 1.0F, 0.7F);
                }
                if (!bossHalfHpUsed && boss.getHealth() <= boss.getMaxHealth() * 0.55F) {
                    bossHalfHpUsed = true;
                    Mob helper = EntityType.SPIDER.create(level);
                    if (helper != null) {
                        configureAttribute(helper, Attributes.MAX_HEALTH, 10.0);
                        helper.setHealth(10.0F);
                        helper.setCustomName(Component.translatable("grimoire.mob.briar_weaver"));
                        tagDungeonEntity(helper);
                        helper.setPos(boss.getX() + 1.5, boss.getY(), boss.getZ() - 1.5);
                        level.addFreshEntity(helper);
                    }
                }
            }
            case MINE_TREMOR -> {
                if (distSq <= 6.0 * 6.0) {
                    player.hurt(level.damageSources().mobAttack(boss), 3.5F);
                    player.setDeltaMovement(player.getDeltaMovement().add(horiz.scale(0.62)).add(0.0, 0.30, 0.0));
                    player.hurtMarked = true;
                    level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.85F, 0.65F);
                }
                boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0));
            }
            case FROST_NOVA -> {
                if (distSq <= 6.5 * 6.5) {
                    player.hurt(level.damageSources().magic(), 3.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 1));
                    player.setDeltaMovement(player.getDeltaMovement().add(horiz.scale(0.45)));
                    player.hurtMarked = true;
                    level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), ModSounds.FROST_RING.get(), SoundSource.HOSTILE, 0.85F, 1.15F);
                }
            }
            case SAND_GUST -> {
                if (distSq <= 7.0 * 7.0) {
                    player.hurt(level.damageSources().mobAttack(boss), 3.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0));
                    boss.setDeltaMovement(horiz.scale(-0.55).add(0.0, 0.24, 0.0));
                    boss.hurtMarked = true;
                    level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), ModSounds.WIND_GUST.get(), SoundSource.HOSTILE, 0.85F, 0.72F);
                }
            }
            case SKY_SURGE -> {
                if (distSq <= 6.8 * 6.8) {
                    player.hurt(level.damageSources().magic(), promotionTrial ? 4.0F : 3.2F);
                    player.setDeltaMovement(player.getDeltaMovement().add(horiz.scale(0.62)).add(0.0, 0.32, 0.0));
                    player.hurtMarked = true;
                }
                boss.setDeltaMovement(horiz.scale(-0.42).add(0.0, 0.42, 0.0));
                boss.hurtMarked = true;
                level.playSound(null, boss.getX(), boss.getY(), boss.getZ(),
                        promotionTrial ? ModSounds.THUNDER_LANCE.get() : ModSounds.WIND_GUST.get(),
                        SoundSource.HOSTILE, 0.85F, 1.15F);
            }
        }
    }

    private void onBossDefeatedAuthentically(ServerLevel level, @Nullable ServerPlayer player, @Nullable UUID dyingBossId) {
        if (stage == DungeonStage.COMPLETED) return;
        stage = DungeonStage.COMPLETED;
        bossEntityId = null;
        bossTelegraphTicks = 0;
        bossBar.setVisible(false);
        bossBar.removeAllPlayers();
        returnPadGraceTicks = 20;

        // Clean up remaining helper minions safely without mutating EntityLookup mid-iteration
        // or prematurely discarding the dying Boss before its vanilla death animation & loot drop!
        cleanupRunEntities(level, dyingBossId);
        if (abyssalVein) {
            AbyssalVeinBuilder.openGate(level, AbyssalVeinBuilder.VICTORY_GATE_Z);
            AbyssalVeinBuilder.activateVictoryAltar(level);
        } else {
            DungeonBuilder.openGate(level, definition, GATE_3_Z);
            DungeonBuilder.activateVictoryAltar(level, definition);
        }

        if (player != null) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.PROMOTION_CHIME.get(), SoundSource.PLAYERS, 0.95F, 1.0F);
            settleRewardsAndProgress(player);
        }
    }

    /**
     * Authoritative, strictly idempotent dungeon reward settlement:
     * - First clear claims spell unlock + first-clear XP & items ONCE (tracked in HunterProfile.claimedFirstClearDungeons)
     * - Repeat clears grant repeat XP & items without duplicating spell unlocks or first-clear bonuses
     * - Inventory overflow items are stored persistently in HunterProfile.pendingRewards
     * - Sends S2CDungeonResultPacket to display the concise post-clear settlement summary screen
     */
    private void settleRewardsAndProgress(ServerPlayer player) {
        HunterProfile profile = HunterDataManager.getProfile(player);
        ResourceLocation rewardKey = definition.id();
        boolean isFirstClear = profile.tryClaimFirstClear(rewardKey);

        if (promotionTrial) {
            profile.markPromotionTrialDCompleted();
            profile.recordDungeonClear(rewardKey);
        } else {
            profile.recordDungeonClear(rewardKey);
            profile.completeQuest(QuestId.DEFEAT_E_BOSS);
        }

        DungeonRewardProfile rp = definition.rewards();
        int xp = isFirstClear ? rp.resolveFirstClearXp() : rp.resolveRepeatClearXp();
        List<HunterProfile.PendingItemReward> items = isFirstClear ? rp.firstClearItems() : rp.repeatClearItems();

        ResourceLocation newlyUnlockedSpell = null;
        if (isFirstClear && rp.firstClearSpellId() != null) {
            if (profile.unlockSpell(rp.firstClearSpellId())) {
                profile.autoSlotIfFree(rp.firstClearSpellId());
                newlyUnlockedSpell = rp.firstClearSpellId();
            }
        }

        HunterDataManager.saveAndSync(player, profile);

        if (xp > 0) {
            player.giveExperiencePoints(xp);
        }
        int overflowCount = HunterDataManager.grantOrQueueItems(player, items);

        player.displayClientMessage(
                Component.translatable("grimoire.dungeon.cleared", definition.getDisplayName())
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                false
        );

        HunterProfile latest = HunterDataManager.getProfile(player);
        if (latest.canPromoteToD()) {
            player.displayClientMessage(
                    Component.translatable("grimoire.dungeon.promotion_ready_hint").withStyle(ChatFormatting.AQUA),
                    false
            );
        } else if (!promotionTrial && latest.isPromotionTrialDUnlocked() && !latest.isPromotionTrialDCompleted()) {
            player.displayClientMessage(
                    Component.translatable("grimoire.dungeon.trial_unlocked_hint").withStyle(ChatFormatting.AQUA),
                    false
            );
        }

        NetworkHandler.sendToPlayer(player, new HunterPackets.S2CDungeonResultPacket(
                definition.id(),
                promotionTrial,
                isFirstClear,
                xp,
                newlyUnlockedSpell,
                items,
                overflowCount
        ));
    }

    private void spawnWave(ServerLevel level, List<DungeonDefinition.MobSpec> specs, double centerZ) {
        int slotIdx = 0;
        for (DungeonDefinition.MobSpec spec : specs) {
            for (int i = 0; i < spec.count(); i++) {
                double xOff = ((slotIdx % 3) - 1) * 3.2;
                double zOff = (slotIdx / 3) * 3.2;
                double sx = 0.5 + xOff;
                double sy = FLOOR_Y + 1.05;
                double sz = centerZ + zOff;
                Mob mob = spawnSingleWaveMob(level, spec, sx, sy, sz);
                if (mob != null) {
                    activeWaveEntries.put(mob.getUUID(), new WaveMobEntry(spec, sx, sy, sz));
                }
                slotIdx++;
            }
        }
    }

    @Nullable
    private Mob spawnSingleWaveMob(ServerLevel level, DungeonDefinition.MobSpec spec, double sx, double sy, double sz) {
        Mob mob = spec.entityType().get().create(level);
        if (mob == null) return null;
        configureAttribute(mob, Attributes.MAX_HEALTH, spec.maxHealth());
        configureAttribute(mob, Attributes.ATTACK_DAMAGE, spec.attackDamage());
        mob.setHealth((float) spec.maxHealth());
        mob.setCustomName(Component.translatable(spec.customNameKey()));
        mob.setPersistenceRequired();
        equipMob(mob, spec.mainHandItem(), spec.helmetItem(), null);
        tagDungeonEntity(mob);

        BlockPos spawnBlock = BlockPos.containing(sx, sy, sz);
        ChunkPos cp = new ChunkPos(spawnBlock);
        level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, cp, 1, 1);
        level.getChunk(spawnBlock);
        mob.setPos(sx, sy, sz);
        mob.setYRot(180.0F);
        return level.addFreshEntity(mob) ? mob : null;
    }

    private void tagDungeonEntity(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        data.putBoolean(TAG_DUNGEON_ENTITY, true);
        data.putInt(TAG_RUN_ID, runId);
    }

    private static void configureAttribute(Mob mob, net.minecraft.world.entity.ai.attributes.Attribute attr, double value) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    private static void equipMob(
            Mob mob,
            @Nullable java.util.function.Supplier<net.minecraft.world.item.Item> mainHand,
            @Nullable java.util.function.Supplier<net.minecraft.world.item.Item> helmet,
            @Nullable java.util.function.Supplier<net.minecraft.world.item.Item> chest
    ) {
        if (mainHand != null) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(mainHand.get()));
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
        if (helmet != null) {
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmet.get()));
            mob.setDropChance(EquipmentSlot.HEAD, 0.0F);
        }
        if (chest != null) {
            mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest.get()));
            mob.setDropChance(EquipmentSlot.CHEST, 0.0F);
        }
    }

    public void cleanupRunEntities(ServerLevel level) {
        cleanupRunEntities(level, null);
    }

    public void cleanupRunEntities(ServerLevel level, @Nullable UUID excludeEntityId) {
        activeWaveEntries.clear();
        bossEntityId = null;
        List<Entity> toDiscard = new java.util.ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e == null || e instanceof ServerPlayer) continue;
            if (excludeEntityId != null && excludeEntityId.equals(e.getUUID())) continue;
            if (e.getPersistentData().getBoolean(TAG_DUNGEON_ENTITY)) {
                toDiscard.add(e);
            }
        }
        for (Entity e : toDiscard) {
            if (!e.isRemoved()) {
                e.discard();
            }
        }
    }

    public void terminate(ServerLevel level) {
        terminated = true;
        bossBar.setVisible(false);
        bossBar.removeAllPlayers();
        if (level != null) {
            cleanupRunEntities(level);
        }
    }
}
