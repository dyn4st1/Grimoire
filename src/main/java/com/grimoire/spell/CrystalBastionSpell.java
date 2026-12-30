package com.grimoire.spell;

import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * D-Rank Earth Spell: Crystal Bastion (晶脉壁垒) — Evolved instant defensive ward + knockback pulse (v0.5.0).
 *
 * - Attribute: EARTH | Type: INSTANT (ALLOW_DURING_CHANT!) | Rank D | Evolved from Stone Aegis (Lv.3+)
 * - Default: 12.0 HP temporary shield for 6.0s (120t) + radial knockback pulse pushing back nearby foes;
 *   360t (18.0s) cooldown.
 */
public final class CrystalBastionSpell implements Spell {
    public static final ResourceLocation ID = HunterProfile.CRYSTAL_BASTION_ID;

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.crystal_bastion",
            "spell.grimoire.crystal_bastion.desc",
            "spell.grimoire.unlock.research_crystal_bastion",
            MagicAttribute.EARTH,
            CastType.INSTANT,
            InstantBehavior.ALLOW_DURING_CHANT,
            () -> 0,
            () -> 20,
            ServerConfig::crystalBastionCooldownTicks,
            ServerConfig::crystalBastionShield,
            () -> 4.5,
            false,
            false,
            0.0,
            ResourceCost.ZERO,
            HunterRank.D,
            0x78D8FF,
            SpellIncantation.NONE
    );

    @Override
    public SpellDefinition getDefinition() { return DEFINITION; }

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
        int lv = SpellMasteryRules.getLevel(caster, ID);
        float shieldHp = SpellMasteryRules.resolveScaledShield(ID, ServerConfig.crystalBastionShield(), lv);
        int durationTicks = SpellMasteryRules.resolveScaledDurationTicks(ID, ServerConfig.crystalBastionDurationTicks(), lv);
        ActiveSpellEffectManager.activateShield(caster, shieldHp, durationTicks);

        // Radial crystal shockwave knockback against nearby enemies
        double kbRadius = 4.5;
        AABB area = caster.getBoundingBox().inflate(kbRadius, 2.5, kbRadius);
        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != caster && e.isAlive() && EntityDamageHandler.isTargetEligible(e, caster));
        Vec3 cPos = caster.position();
        for (LivingEntity foe : nearby) {
            Vec3 away = foe.position().subtract(cPos);
            double horizLen = Math.hypot(away.x, away.z);
            double nx = horizLen > 1.0e-4 ? away.x / horizLen : 1.0;
            double nz = horizLen > 1.0e-4 ? away.z / horizLen : 0.0;
            foe.push(nx * 1.15, 0.34, nz * 1.15);
            foe.hurtMarked = true;
        }

        NetworkHandler.sendToNearby(
                level, caster.getX(), caster.getY() + 1.0, caster.getZ(), 56.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_CRYSTAL_BASTION,
                        castId,
                        caster.getX(), caster.getY() + 1.0, caster.getZ(),
                        lockedYaw, lockedPitch,
                        caster.getId(),
                        durationTicks / 20.0F,
                        caster.getX(), caster.getY() + 1.0, caster.getZ()
                )
        );
        level.playSound(null, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                ModSounds.STONE_AEGIS.get(), SoundSource.PLAYERS, 1.0F, 1.18F);
        level.playSound(null, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9F, 0.92F);
    }
}
