package com.grimoire.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * E-Rank Custom Entity #1: Withered Treant (枯界树灵 — Withered Forest).
 * Uses telegraphed root-snare & thorn burst control around nearby hunters.
 */
public final class WitheredTreantEntity extends GrimoireDungeonMob {
    public WitheredTreantEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(22.0, 3.8, 0.24, 3.0);
    }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 36.0 && this.hasLineOfSight(target);
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, getX(), getY() + 1.2, getZ(),
                SoundEvents.VINE_PLACE, SoundSource.HOSTILE, 0.9F, 0.65F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (this.distanceToSqr(target) <= 42.0) {
            target.hurt(this.level().damageSources().mobAttack(this), 2.5F);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 1));
            this.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.VINE_BREAK, SoundSource.HOSTILE, 1.0F, 0.72F);
        }
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) { return SoundEvents.WOOD_HIT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WOOD_BREAK; }
}
