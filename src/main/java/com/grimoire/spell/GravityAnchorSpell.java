package com.grimoire.spell;

import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * D-Rank Gravity Spell: Gravity Anchor (重锚) (v0.5.0).
 *
 * - Attribute: GRAVITY | Type: CHANTED | Rank D | Unlocked via Abyssal Vein Heavy Anchor Blueprint research
 * - Default: 30t (1.5s) chant, target point up to 16m, 5.0m radius, 60t (3.0s) continuous inward pull + slowness,
 *   detonating for 12.0 implosion damage upon expiry; 240t (12.0s) cooldown.
 */
public final class GravityAnchorSpell implements Spell {
    public static final ResourceLocation ID = HunterProfile.GRAVITY_ANCHOR_ID;

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"重力汇聚于此，", "沉降万物！"},
            new String[]{"重力よ、", "ここに集え。"},
            new String[]{"Gravity, converge here—", "bind them down!"}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.gravity_anchor",
            "spell.grimoire.gravity_anchor.desc",
            "spell.grimoire.unlock.research_gravity_anchor",
            MagicAttribute.GRAVITY,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::gravityAnchorChantTicks,
            () -> 120,
            ServerConfig::gravityAnchorCooldownTicks,
            ServerConfig::gravityAnchorDamage,
            ServerConfig::gravityAnchorRadius,
            false,
            false,
            0.35,
            ResourceCost.ZERO,
            HunterRank.D,
            0x9D6BFF,
            INCANTATION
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
        Vec3 eye = caster.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(lockedPitch, lockedYaw);
        double maxCastRange = 16.0;
        Vec3 end = eye.add(look.scale(maxCastRange));

        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 center = (hit.getType() == HitResult.Type.BLOCK)
                ? hit.getLocation().add(0.0, 0.35, 0.0)
                : eye.add(look.scale(9.0));

        int lv = SpellMasteryRules.getLevel(caster, ID);
        float radius = (float) SpellMasteryRules.resolveScaledRange(ID, ServerConfig.gravityAnchorRadius(), lv);
        float finalDmg = SpellMasteryRules.resolveScaledDamage(ID, ServerConfig.gravityAnchorDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.GRAVITY);
        int durationTicks = SpellMasteryRules.resolveScaledDurationTicks(ID, ServerConfig.gravityAnchorDurationTicks(), lv);

        ActiveSpellEffectManager.spawnGravityAnchor(level, caster, center, radius, finalDmg, durationTicks);

        NetworkHandler.sendToNearby(
                level, center.x, center.y, center.z, 64.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_GRAVITY_ANCHOR,
                        castId,
                        center.x, center.y, center.z,
                        lockedYaw, lockedPitch,
                        durationTicks,
                        radius,
                        center.x, center.y, center.z
                )
        );
        level.playSound(null, center.x, center.y, center.z,
                ModSounds.SPATIAL_HUM.get(), SoundSource.PLAYERS, 1.0F, 0.62F);
        level.playSound(null, center.x, center.y, center.z,
                ModSounds.SPATIAL_RUPTURE.get(), SoundSource.PLAYERS, 0.60F, 0.72F);
    }
}
