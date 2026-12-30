package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * Basic Spell: Stone Aegis (岩障) — Instant non-stacking defensive rock barrier (v0.4.1).
 *
 * - Attribute: EARTH (岩) | Type: INSTANT (ALLOW_DURING_CHANT!)
 * - Default: 6.0 HP temporary shield for 5.0s (100t), 12.0s (240t) CD; never stacks above maxShield.
 * - May be activated MID-CHANT without interrupting or resetting an ongoing chant!
 * - Unlocks on first clear of Silent Mine (沉寂矿井).
 */
public final class StoneAegisSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("stone_aegis");

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.stone_aegis",
            "spell.grimoire.stone_aegis.desc",
            "spell.grimoire.unlock.silent_mine",
            MagicAttribute.EARTH,
            CastType.INSTANT,
            InstantBehavior.ALLOW_DURING_CHANT,
            () -> 0,
            () -> 20,
            ServerConfig::stoneAegisCooldownTicks,
            ServerConfig::stoneAegisShield,
            () -> 0.0,
            false,
            false,
            0.0,
            ResourceCost.ZERO,
            HunterRank.E,
            0xD4A86A,
            SpellIncantation.NONE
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
        int lv = SpellMasteryRules.getLevel(caster, ID);
        float shieldHp = SpellMasteryRules.resolveScaledShield(ID, ServerConfig.stoneAegisShield(), lv);
        int durationTicks = SpellMasteryRules.resolveScaledDurationTicks(ID, ServerConfig.stoneAegisDurationTicks(), lv);
        ActiveSpellEffectManager.activateStoneAegis(caster, shieldHp, durationTicks);

        NetworkHandler.sendToNearby(
                level, caster.getX(), caster.getY() + 1.0, caster.getZ(), 48.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_STONE_AEGIS,
                        castId,
                        caster.getX(), caster.getY() + 1.0, caster.getZ(),
                        lockedYaw, lockedPitch,
                        caster.getId(),
                        durationTicks / 20.0F,
                        caster.getX(), caster.getY() + 1.0, caster.getZ()
                )
        );
        level.playSound(null, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                ModSounds.STONE_AEGIS.get(), SoundSource.PLAYERS, 0.95F, 0.96F);
    }
}
