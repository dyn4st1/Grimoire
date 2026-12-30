package com.grimoire.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * E-Rank Custom Entity #3: Frost Crystal Hound (霜晶猎兽 — Permafrost Wastes).
 * High-speed leaping frost hunter whose bites apply chilling Slowness.
 */
public final class FrostCrystalHoundEntity extends GrimoireDungeonMob {
    public FrostCrystalHoundEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(18.0, 3.6, 0.34, 2.0);
    }

    @Override
    protected int getSpecialTelegraphDuration() { return 12; }

    @Override
    protected int getSpecialCooldownTicks() { return 70; }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        double d2 = this.distanceToSqr(target);
        return d2 >= 9.0 && d2 <= 64.0 && this.hasLineOfSight(target);
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, getX(), getY() + 0.6, getZ(),
                SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 0.8F, 1.35F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        Vec3 toTarget = target.position().subtract(this.position());
        Vec3 horiz = new Vec3(toTarget.x, 0.0, toTarget.z);
        if (horiz.lengthSqr() > 1.0e-4) {
            Vec3 dash = horiz.normalize().scale(0.88);
            this.setDeltaMovement(dash.x, 0.34, dash.z);
            this.hurtMarked = true;
            this.level().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.65F, 1.45F);
        }
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 0));
        }
        return hit;
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) { return SoundEvents.WOLF_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.AMETHYST_BLOCK_BREAK; }
}
