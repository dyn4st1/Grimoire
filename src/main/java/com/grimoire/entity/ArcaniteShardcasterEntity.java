package com.grimoire.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * D-Rank Abyssal Vein Monster 2: Arcanite Shardcaster (魔晶投射体) (v0.5.0).
 * Hovering crystal caster (~28 HP) that telegraphs for 1.0s then fires a dodgeable arcane crystal lance.
 */
public class ArcaniteShardcasterEntity extends GrimoireDungeonMob {
    public ArcaniteShardcasterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseMobAttributes(28.0, 4.5, 0.23, 2.0);
    }

    @Override
    protected boolean canStartSpecialAttack(LivingEntity target) {
        double d2 = this.distanceToSqr(target);
        return d2 >= 9.0 && d2 <= 256.0 && this.hasLineOfSight(target);
    }

    @Override protected int getSpecialTelegraphDuration() { return 20; }
    @Override protected int getSpecialCooldownTicks() { return 80; }

    @Override
    protected void onStartSpecialTelegraph(LivingEntity target) {
        this.level().playSound(null, this.getX(), this.getY() + 1.4, this.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.95F, 1.55F);
    }

    @Override
    protected void performSpecialAttack(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel sLevel)) return;
        Vec3 from = this.getEyePosition();
        Vec3 aim = target.getBoundingBox().getCenter().subtract(from).normalize();

        // Dodgeable high-speed projectile bolt (cleanly avoids instant hitscan unfairness!)
        SmallFireball bolt = new SmallFireball(sLevel, this, aim.x * 0.14, aim.y * 0.14, aim.z * 0.14);
        bolt.setPos(from.x + aim.x * 0.8, from.y - 0.1, from.z + aim.z * 0.8);
        bolt.setDeltaMovement(aim.scale(0.95));
        sLevel.addFreshEntity(bolt);
        sLevel.sendParticles(ParticleTypes.END_ROD, from.x + aim.x, from.y, from.z + aim.z, 6, 0.12, 0.12, 0.12, 0.02);
        sLevel.playSound(null, from.x, from.y, from.z,
                SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 0.9F, 1.45F);
    }
}
