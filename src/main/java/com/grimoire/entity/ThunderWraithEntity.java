package com.grimoire.entity;

import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.SpellOcclusionHelper;
import net.minecraft.server.level.ServerLevel;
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
 * E-Rank Custom Entity #5: Thunder Wraith (雷鸣异灵 — Shattered Sky).
 * Charges a clear 1.0s telegraphed linear piercing lightning strike along its locked aim vector (dodgeable!).
 */
public final class ThunderWraithEntity extends GrimoireDungeonMob {
    private Vec3 lockedAimDir = null;

    public ThunderWraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(20.0, 3.8, 0.27, 2.0);
    }

    @Override
    protected int getSpecialTelegraphDuration() { return 20; }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        return this.distanceToSqr(target) <= 196.0 && this.hasLineOfSight(target);
    }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(this.getEyePosition());
        lockedAimDir = delta.lengthSqr() > 1.0e-4 ? delta.normalize() : this.getLookAngle();
        this.level().playSound(null, getX(), getY() + 1.4, getZ(),
                ModSounds.RIFT_CHARGE.get(), SoundSource.HOSTILE, 0.85F, 1.35F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sLevel)) return;
        Vec3 origin = this.getEyePosition();
        Vec3 dir = lockedAimDir != null ? lockedAimDir : this.getLookAngle();
        lockedAimDir = null;

        double maxLen = 16.0;
        double stopDist = SpellOcclusionHelper.computeSolidStopDistance(sLevel, origin, dir, maxLen, this);
        Vec3 end = origin.add(dir.scale(stopDist));

        if (target.getBoundingBox().inflate(0.55).clip(origin, end).isPresent()) {
            target.hurt(sLevel.damageSources().magic(), 4.0F);
        }

        NetworkHandler.sendToNearby(
                sLevel, origin.x, origin.y, origin.z, 56.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_THUNDER_LANCE,
                        this.getId(),
                        origin.x, origin.y, origin.z,
                        this.getYRot(), this.getXRot(),
                        0, (float) stopDist,
                        end.x, end.y, end.z
                )
        );
        sLevel.playSound(null, origin.x, origin.y, origin.z,
                ModSounds.THUNDER_LANCE.get(), SoundSource.HOSTILE, 0.85F, 1.25F);
    }

    @Override
    protected SoundEvent getHurtSound(@NotNull DamageSource source) { return SoundEvents.VEX_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.VEX_DEATH; }
}
