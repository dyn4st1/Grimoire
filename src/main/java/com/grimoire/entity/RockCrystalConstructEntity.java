package com.grimoire.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * E-Rank Custom Entity #2: Rock Crystal Construct (岩晶造物 — Silent Mine).
 * High natural armor with a clear 1.0s telegraphed heavy seismic ground slam.
 */
public final class RockCrystalConstructEntity extends GrimoireDungeonMob {
    public RockCrystalConstructEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(26.0, 4.5, 0.21, 6.0);
    }

    @Override
    protected int getSpecialTelegraphDuration() { return 22; }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 22.0;
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, getX(), getY() + 1.0, getZ(),
                SoundEvents.DEEPSLATE_STEP, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (this.distanceToSqr(target) <= 28.0) {
            target.hurt(this.level().damageSources().mobAttack(this), 4.5F);
            Vec3 away = target.position().subtract(this.position());
            Vec3 h = new Vec3(away.x, 0.0, away.z);
            h = h.lengthSqr() > 1.0e-4 ? h.normalize() : new Vec3(0, 0, 1);
            target.setDeltaMovement(target.getDeltaMovement().add(h.scale(0.65)).add(0.0, 0.30, 0.0));
            target.hurtMarked = true;
            this.level().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.75F, 0.70F);
        }
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) { return SoundEvents.DEEPSLATE_HIT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.DEEPSLATE_BREAK; }
}
