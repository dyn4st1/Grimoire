package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Basic Spell: Frost Ring (霜环) — Expanding radial frostnova with chill slow (v0.4.1).
 *
 * - Attribute: WATER | Type: CHANTED (1.0s = 20t)
 * - Default: 4.0m radius, 4.0 dmg + 4.0s (80t) Slowness II, 8.0s (160t) CD, wall-occluded.
 * - Unlocks on first clear of Permafrost Wastes (永霜废土).
 */
public final class FrostRingSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("frost_ring");

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"寒意凝结，", "万物渐寂。"},
            new String[]{"寒気は凝結し、", "万象は静まりゆく。"},
            new String[]{"Frost condenses,", "all falls still."}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.frost_ring",
            "spell.grimoire.frost_ring.desc",
            "spell.grimoire.unlock.permafrost_wastes",
            MagicAttribute.WATER,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::frostRingChantTicks,
            () -> 120,
            ServerConfig::frostRingCooldownTicks,
            ServerConfig::frostRingDamage,
            ServerConfig::frostRingRadius,
            false,
            false,
            0.30,
            ResourceCost.ZERO,
            HunterRank.E,
            0x7ED8FF,
            INCANTATION
    );

    @Override
    public SpellDefinition getDefinition() {
        return DEFINITION;
    }

    @Override
    public void executeServer(
            ServerPlayer caster,
            int castId,
            float lockedYaw,
            float lockedPitch,
            SeveranceAngle angle,
            int clientViewDistanceChunks
    ) {
        ServerLevel level = caster.serverLevel();
        Vec3 center = caster.position().add(0.0, 0.9, 0.0);
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double radius = SpellMasteryRules.resolveScaledRange(ID, ServerConfig.frostRingRadius(), lv);
        float damage = SpellMasteryRules.resolveScaledDamage(ID, ServerConfig.frostRingDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.WATER);
        int slowTicks = SpellMasteryRules.resolveScaledDurationTicks(ID, ServerConfig.frostRingSlowTicks(), lv);
        DamageSource source = ModDamageTypes.createFrostRingSource(level, caster);

        AABB box = new AABB(
                center.x - radius, center.y - 2.0, center.z - radius,
                center.x + radius, center.y + 2.5, center.z + radius
        );
        double rSq = radius * radius;
        for (Entity e : level.getEntities(caster, box, ent -> ent.isAlive() && !ent.isSpectator())) {
            if (!(e instanceof LivingEntity living)) continue;
            if (living.getUUID().equals(caster.getUUID())) continue;
            if (!EntityDamageHandler.isTargetEligible(living, caster)) continue;
            Vec3 targetPos = living.getBoundingBox().getCenter();
            double dx = targetPos.x - center.x;
            double dz = targetPos.z - center.z;
            if (dx * dx + dz * dz > rSq) continue;
            if (!SpellOcclusionHelper.hasSolidLineOfSight(level, center, targetPos, caster)) continue;

            if (damage > 0.0F) {
                living.hurt(source, damage);
            }
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 1));
        }

        NetworkHandler.sendToNearby(
                level, caster.getX(), caster.getY() + 0.15, caster.getZ(), 48.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_FROST_RING,
                        castId,
                        caster.getX(), caster.getY() + 0.12, caster.getZ(),
                        lockedYaw, lockedPitch,
                        0,
                        (float) radius,
                        caster.getX(), caster.getY() + 0.12, caster.getZ()
                )
        );
        level.playSound(null, caster.getX(), caster.getY() + 0.5, caster.getZ(),
                ModSounds.FROST_RING.get(), SoundSource.PLAYERS, 0.95F, 1.02F);
    }
}
