package com.grimoire.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * Shared base class for original registered Grimoire Fallen Realm dungeon entities (v0.5.0).
 * Provides reliable combat pathing, synchronized attack-telegraph state for animations,
 * and extensible special-ability cooldown scheduling.
 */
public abstract class GrimoireDungeonMob extends Monster {
    private static final EntityDataAccessor<Integer> DATA_TELEGRAPH =
            SynchedEntityData.defineId(GrimoireDungeonMob.class, EntityDataSerializers.INT);

    protected int specialCooldown = 70;

    protected GrimoireDungeonMob(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_TELEGRAPH, 0);
    }

    public int getTelegraphTicks() {
        return this.entityData.get(DATA_TELEGRAPH);
    }

    protected void setTelegraphTicks(int ticks) {
        this.entityData.set(DATA_TELEGRAPH, Math.max(0, ticks));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.12, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide && this.isAlive() && !this.isNoAi()) {
            LivingEntity target = this.getTarget();
            int tele = getTelegraphTicks();
            if (tele > 0) {
                setTelegraphTicks(tele - 1);
                if (tele == 1 && target != null && target.isAlive()) {
                    performSpecialAttack(target);
                }
            } else if (target != null && target.isAlive()) {
                if (--specialCooldown <= 0) {
                    if (canStartSpecialAttack(target)) {
                        int windup = getSpecialTelegraphDuration();
                        setTelegraphTicks(windup);
                        specialCooldown = getSpecialCooldownTicks();
                        onStartSpecialTelegraph(target);
                    } else {
                        specialCooldown = 15;
                    }
                }
            }
        }
    }

    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 64.0 && this.hasLineOfSight(target);
    }

    protected int getSpecialTelegraphDuration() { return 18; }
    protected int getSpecialCooldownTicks() { return 95; }

    protected void onStartSpecialTelegraph(LivingEntity target) {}
    protected void performSpecialAttack(LivingEntity target) {}

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) {
        return SoundEvents.GENERIC_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    public static AttributeSupplier.Builder baseMobAttributes(double maxHp, double dmg, double speed, double armor) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, maxHp)
                .add(Attributes.ATTACK_DAMAGE, dmg)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }
}
