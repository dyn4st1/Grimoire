package com.grimoire.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * D-Rank Abyssal Vein Monster 3: Gravity Warden (重力守卫) (v0.5.0).
 * Heavy crystal-armored gravity elite (~54 HP, high knockback resistance) that telegraphs for 1.2s
 * before unleashing a Gravity Pull + Ground Slam AoE.
 */
public class GravityWardenEntity extends GrimoireDungeonMob {
    public GravityWardenEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 22;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(54.0, 8.0, 0.21, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.72);
    }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 81.0 && this.hasLineOfSight(target);
    }

    @Override protected int getSpecialTelegraphDuration() { return 24; }
    @Override protected int getSpecialCooldownTicks() { return 115; }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, this.getX(), this.getY() + 1.0, this.getZ(),
                SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.0F, 0.65F);
        // Gentle initial gravity tug as visual/tactile telegraph
        Vec3 pull = this.position().subtract(target.position()).normalize().scale(0.32);
        target.push(pull.x, 0.08, pull.z);
        target.hurtMarked = true;
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sLevel)) return;
        AABB zone = this.getBoundingBox().inflate(5.2, 2.5, 5.2);
        for (Player p : sLevel.getEntitiesOfClass(Player.class, zone,
                pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
            p.hurt(this.damageSources().mobAttack(this), 9.0F);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            p.push(0.0, -0.35, 0.0);
            p.hurtMarked = true;
        }
        sLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY() + 0.5, this.getZ(),
                18, 2.0, 0.3, 2.0, 0.06);
        sLevel.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(),
                SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.15F, 0.58F);
    }
}
