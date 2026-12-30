package com.grimoire.entity;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * D-Rank Abyssal Vein Monster 1: Crystal Stalker (晶骸潜行者) (v0.5.0).
 * Agile crystalline predator (~34 HP) with a telegraphed crystal-claw lunge strike.
 */
public class CrystalStalkerEntity extends GrimoireDungeonMob {
    public CrystalStalkerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(34.0, 6.0, 0.30, 4.0);
    }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        double d2 = this.distanceToSqr(target);
        return d2 >= 6.0 && d2 <= 64.0 && this.hasLineOfSight(target);
    }

    @Override protected int getSpecialTelegraphDuration() { return 16; }
    @Override protected int getSpecialCooldownTicks() { return 85; }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, this.getX(), this.getY() + 0.8, this.getZ(),
                SoundEvents.AMETHYST_CLUSTER_STEP, SoundSource.HOSTILE, 0.9F, 1.35F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        Vec3 dir = target.position().subtract(this.position());
        double len = Math.max(0.1, dir.horizontalDistance());
        this.setDeltaMovement(dir.x / len * 1.15, 0.34, dir.z / len * 1.15);
        this.hurtMarked = true;
        if (this.distanceToSqr(target) <= 16.0) {
            target.hurt(this.damageSources().mobAttack(this), 7.5F);
            this.level().playSound(null, target.getX(), target.getY() + 0.8, target.getZ(),
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 0.85F, 1.1F);
        }
    }
}
