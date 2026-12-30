package com.grimoire.entity;

import com.grimoire.registry.ModSounds;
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
 * E-Rank Custom Entity #4: Ember Sentinel (余烬卫士 — Amber Ruins).
 * Summons a brief telegraphed scorching ground zone at target coordinates without lighting blocks on fire.
 */
public final class EmberSentinelEntity extends GrimoireDungeonMob {
    private Vec3 pendingScorchPos = null;

    public EmberSentinelEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(21.0, 3.8, 0.25, 3.0);
    }

    @Override
    public boolean fireImmune() { return true; }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 100.0 && this.hasLineOfSight(target);
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        pendingScorchPos = target.position();
        this.level().playSound(null, pendingScorchPos.x, pendingScorchPos.y, pendingScorchPos.z,
                SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 0.8F, 1.15F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        Vec3 pos = pendingScorchPos != null ? pendingScorchPos : target.position();
        pendingScorchPos = null;
        if (target.position().distanceToSqr(pos) <= 9.0) {
            target.hurt(this.level().damageSources().onFire(), 3.0F);
            target.setSecondsOnFire(2);
        }
        this.level().playSound(null, pos.x, pos.y, pos.z,
                ModSounds.EMBER_SIGIL.get(), SoundSource.HOSTILE, 0.75F, 1.15F);
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) { return SoundEvents.BLAZE_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.BLAZE_DEATH; }
}
