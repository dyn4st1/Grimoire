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
 * Basic Spell: Vital Breath (生息) — Life restoration chant (v0.4.1).
 *
 * - Attribute: LIFE | Type: CHANTED (1.5s = 30t) | Default: Heal 6.0 HP, 20.0s (400t) CD
 * - Unlocks on first clear of Withered Forest (枯木之森).
 */
public final class VitalBreathSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("vital_breath");

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"残息复燃，", "生命回响。"},
            new String[]{"残息は再び燃え、", "命が響き渡る。"},
            new String[]{"Fading breath rekindles,", "life echoes anew."}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.vital_breath",
            "spell.grimoire.vital_breath.desc",
            "spell.grimoire.unlock.withered_forest",
            MagicAttribute.LIFE,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::vitalBreathChantTicks,
            () -> 120,
            ServerConfig::vitalBreathCooldownTicks,
            ServerConfig::vitalBreathHeal,
            () -> 0.0,
            false,
            false,
            0.25,
            ResourceCost.ZERO,
            HunterRank.E,
            0x76EB94,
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
        int lv = SpellMasteryRules.getLevel(caster, ID);
        float healAmount = SpellMasteryRules.resolveScaledHeal(ID, ServerConfig.vitalBreathHeal(), lv);
        if (healAmount > 0.0F) {
            caster.heal(healAmount);
        }

        NetworkHandler.sendToNearby(
                level, caster.getX(), caster.getY() + 0.5, caster.getZ(), 48.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_VITAL_BREATH,
                        castId,
                        caster.getX(), caster.getY() + 0.15, caster.getZ(),
                        lockedYaw, lockedPitch,
                        0,
                        1.8F,
                        caster.getX(), caster.getY() + 1.8, caster.getZ()
                )
        );
        level.playSound(null, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                ModSounds.VITAL_BREATH.get(), SoundSource.PLAYERS, 0.90F, 1.0F);
    }
}
