package com.grimoire.entity;

import com.grimoire.dungeon.DungeonInstance;
import com.grimoire.registry.ModEntities;
import com.grimoire.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * D+ Boss: Heart of the Vein (矿脉之心) — 180 HP Two-Phase Abyssal Vein Boss (v0.5.0).
 *
 * Phase 1 (Crystal Shielded):
 * - Spawns 3 destructible {@link ResonancePillarEntity} obelisks around the sanctum.
 * - While >= 1 Resonance Pillar stands alive, the Boss gains 80% Damage Reduction!
 * - Shattering all 3 pillars cleanly breaks the shield and transitions to Phase 2!
 *
 * Phase 2 (Unleashed):
 * - Takes full 100% damage and cycles 4 distinct, fair, telegraphed mechanics:
 *   0: Gravity Crush (重力压制 — 26t telegraph -> gravity tug + slowness + crush damage)
 *   1: Seismic Fracture (地面裂震 — 28t telegraph -> expanding ground ring shockwave)
 *   2: Crystal Barrage (晶石齐射 — 22t telegraph -> 3 aimed dodgeable crystal bolts)
 *   3: Gravity Field Bind (范围束缚 — 24t telegraph -> delayed 4.5m implosion zone at player's spot!)
 */
public class HeartOfTheVeinEntity extends GrimoireDungeonMob {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(HeartOfTheVeinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_PILLARS =
            SynchedEntityData.defineId(HeartOfTheVeinEntity.class, EntityDataSerializers.INT);

    public static final int PHASE_1_SHIELDED = 1;
    public static final int PHASE_2_UNLEASHED = 2;

    private final List<UUID> pillarIds = new ArrayList<>();
    private boolean pillarsSpawned = false;
    private int attackCycle = 0;
    private int pendingSkillKind = 0;

    // Delayed Phase 2 hazard zone (Field Bind)
    private Vec3 pendingBindCenter = null;
    private int pendingBindTicks = 0;

    public HeartOfTheVeinEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 90;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(180.0, 9.0, 0.24, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.FOLLOW_RANGE, 44.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, PHASE_1_SHIELDED);
        this.entityData.define(DATA_ACTIVE_PILLARS, 0);
    }

    public int getBossPhase() { return this.entityData.get(DATA_PHASE); }
    public int getActivePillarCount() { return this.entityData.get(DATA_ACTIVE_PILLARS); }
    public List<UUID> getPillarIds() { return pillarIds; }

    /** Spawns 3 Resonance Crystal Pillars in a triangle around the Boss arena. */
    public void spawnResonancePillars(ServerLevel level, int runId) {
        if (pillarsSpawned) return;
        pillarsSpawned = true;
        double cx = this.getX();
        double cy = this.getY();
        double cz = this.getZ();
        double[][] offsets = {
                {-10.0, -7.0},
                {10.0, -7.0},
                {0.0, 10.0}
        };
        for (int i = 0; i < offsets.length; i++) {
            ResonancePillarEntity pillar = ModEntities.RESONANCE_PILLAR.get().create(level);
            if (pillar == null) continue;
            pillar.setPos(cx + offsets[i][0], cy, cz + offsets[i][1]);
            pillar.setCustomName(Component.translatable("entity.grimoire.resonance_pillar")
                    .copy().withStyle(ChatFormatting.LIGHT_PURPLE));
            pillar.setCustomNameVisible(true);
            pillar.setPersistenceRequired();
            pillar.getPersistentData().putBoolean(DungeonInstance.TAG_DUNGEON_ENTITY, true);
            pillar.getPersistentData().putInt(DungeonInstance.TAG_RUN_ID, runId);
            level.addFreshEntity(pillar);
            pillarIds.add(pillar.getUUID());
        }
        this.entityData.set(DATA_ACTIVE_PILLARS, pillarIds.size());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || !this.isAlive()) return;
        ServerLevel sLevel = (ServerLevel) this.level();

        // Phase 1 pillar tracking & automatic Phase 2 transition when all 3 pillars shatter!
        if (getBossPhase() == PHASE_1_SHIELDED && pillarsSpawned) {
            int alive = 0;
            Iterator<UUID> it = pillarIds.iterator();
            while (it.hasNext()) {
                Entity e = sLevel.getEntity(it.next());
                if (e instanceof LivingEntity le && le.isAlive()) {
                    alive++;
                    // Subtle harmonic shimmer particle along pillar every 10 ticks
                    if (this.tickCount % 10 == 0) {
                        sLevel.sendParticles(ParticleTypes.END_ROD,
                                (this.getX() + le.getX()) * 0.5, this.getY() + 1.8, (this.getZ() + le.getZ()) * 0.5,
                                2, 0.15, 0.15, 0.15, 0.01);
                    }
                } else {
                    it.remove();
                }
            }
            this.entityData.set(DATA_ACTIVE_PILLARS, alive);

            if (alive == 0) {
                enterPhase2(sLevel);
            }
        }

        // Tick delayed Gravity Field Bind hazard detonation
        if (pendingBindCenter != null && pendingBindTicks > 0) {
            pendingBindTicks--;
            if (pendingBindTicks % 6 == 0) {
                sLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
                        pendingBindCenter.x, pendingBindCenter.y + 0.3, pendingBindCenter.z,
                        8, 1.8, 0.15, 1.8, 0.03);
            }
            if (pendingBindTicks == 0) {
                AABB detBox = new AABB(
                        pendingBindCenter.x - 4.5, pendingBindCenter.y - 1.5, pendingBindCenter.z - 4.5,
                        pendingBindCenter.x + 4.5, pendingBindCenter.y + 3.5, pendingBindCenter.z + 4.5
                );
                for (Player p : sLevel.getEntitiesOfClass(Player.class, detBox,
                        pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
                    p.hurt(this.damageSources().mobAttack(this), 10.5F);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
                }
                sLevel.playSound(null, pendingBindCenter.x, pendingBindCenter.y, pendingBindCenter.z,
                        ModSounds.SPATIAL_RUPTURE.get(), SoundSource.HOSTILE, 1.0F, 0.72F);
                pendingBindCenter = null;
            }
        }
    }

    private void enterPhase2(ServerLevel level) {
        this.entityData.set(DATA_PHASE, PHASE_2_UNLEASHED);
        level.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                ModSounds.SPATIAL_RUPTURE.get(), SoundSource.HOSTILE, 1.35F, 0.78F);
        level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.6, this.getZ(), 4, 1.0, 1.0, 1.0, 0.0);
        for (Player p : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(42.0))) {
            p.displayClientMessage(Component.translatable("grimoire.boss.heart_vein.phase2")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
        }
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        // Phase 1 Crystal Shield: 80% Damage Reduction while Resonance Pillars remain (except execution / /kill)
        if (!this.level().isClientSide
                && getBossPhase() == PHASE_1_SHIELDED
                && getActivePillarCount() > 0
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount *= 0.20F;
            this.level().playSound(null, this.getX(), this.getY() + 1.2, this.getZ(),
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 0.85F, 1.4F);
        }
        return super.hurt(source, amount);
    }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 625.0; // 25m sanctum radius
    }

    @Override
    protected int getSpecialTelegraphDuration() {
        if (getBossPhase() == PHASE_1_SHIELDED) return 22;
        return switch (pendingSkillKind) {
            case 0 -> 26; // Gravity Crush
            case 1 -> 28; // Seismic Fracture
            case 2 -> 22; // Crystal Barrage
            default -> 24; // Gravity Field Bind
        };
    }

    @Override
    protected int getSpecialCooldownTicks() {
        return getBossPhase() == PHASE_1_SHIELDED ? 95 : 78;
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sLevel)) return;
        if (getBossPhase() == PHASE_1_SHIELDED) {
            pendingSkillKind = 2; // Crystal Barrage while pillars shield Boss
        } else {
            pendingSkillKind = attackCycle % 4;
            attackCycle++;
        }

        String warnKey = switch (pendingSkillKind) {
            case 0 -> "grimoire.boss.heart_vein.warn_gravity_crush";
            case 1 -> "grimoire.boss.heart_vein.warn_seismic";
            case 2 -> "grimoire.boss.heart_vein.warn_barrage";
            default -> "grimoire.boss.heart_vein.warn_bind";
        };
        if (target instanceof Player p) {
            p.displayClientMessage(Component.translatable(warnKey).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        }
        sLevel.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.15F, 0.72F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sLevel)) return;
        switch (pendingSkillKind) {
            case 0 -> { // Gravity Crush
                AABB box = this.getBoundingBox().inflate(12.0, 6.0, 12.0);
                for (Player p : sLevel.getEntitiesOfClass(Player.class, box,
                        pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
                    Vec3 pull = this.position().subtract(p.position()).normalize().scale(0.55);
                    p.push(pull.x, -0.45, pull.z);
                    p.hurtMarked = true;
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    if (p.distanceTo(this) <= 8.5F) {
                        p.hurt(this.damageSources().mobAttack(this), 8.5F);
                    }
                }
                sLevel.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(),
                        ModSounds.SPATIAL_HUM.get(), SoundSource.HOSTILE, 1.1F, 0.58F);
            }
            case 1 -> { // Seismic Fracture
                AABB box = this.getBoundingBox().inflate(7.8, 3.0, 7.8);
                for (Player p : sLevel.getEntitiesOfClass(Player.class, box,
                        pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
                    p.hurt(this.damageSources().mobAttack(this), 11.0F);
                    Vec3 away = p.position().subtract(this.position()).normalize().scale(0.95);
                    p.push(away.x, 0.42, away.z);
                    p.hurtMarked = true;
                }
                sLevel.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.4, this.getZ(), 24, 3.2, 0.2, 3.2, 0.1);
                sLevel.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(),
                        ModSounds.DISTANT_COLLAPSE.get(), SoundSource.HOSTILE, 1.1F, 1.05F);
            }
            case 2 -> { // Crystal Barrage (3 fanned dodgeable bolts)
                Vec3 from = this.getEyePosition();
                Vec3 baseDir = target.getBoundingBox().getCenter().subtract(from).normalize();
                double[] yawOff = {-0.14, 0.0, 0.14};
                for (double ang : yawOff) {
                    double cos = Math.cos(ang), sin = Math.sin(ang);
                    double dx = baseDir.x * cos - baseDir.z * sin;
                    double dz = baseDir.x * sin + baseDir.z * cos;
                    SmallFireball bolt = new SmallFireball(sLevel, this, dx * 0.15, baseDir.y * 0.15, dz * 0.15);
                    bolt.setPos(from.x + dx * 1.1, from.y, from.z + dz * 1.1);
                    bolt.setDeltaMovement(dx * 0.92, baseDir.y * 0.92, dz * 0.92);
                    sLevel.addFreshEntity(bolt);
                }
                sLevel.playSound(null, from.x, from.y, from.z,
                        SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 1.1F, 1.25F);
            }
            default -> { // Gravity Field Bind (1.5s delayed 4.5m detonation at player's spot!)
                pendingBindCenter = target.position();
                pendingBindTicks = 30;
                sLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
                        pendingBindCenter.x, pendingBindCenter.y + 0.3, pendingBindCenter.z,
                        14, 1.8, 0.2, 1.8, 0.04);
            }
        }
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        return SoundEvents.DEEPSLATE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.END_PORTAL_SPAWN;
    }
}
