package com.grimoire.spell;

import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.hunter.HunterRank;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/**
 * Data-driven definition for every spell inscribed in Project Grimoire (v0.4.1).
 */
public record SpellDefinition(
        ResourceLocation id,
        String translationKey,
        String descriptionKey,
        String unlockConditionKey,
        MagicAttribute attribute,
        CastType castType,
        InstantBehavior instantBehavior,
        Supplier<Integer> chantDurationTicks,
        Supplier<Integer> maxReadyHoldTicks,
        Supplier<Integer> cooldownTicks,
        Supplier<Float> baseDamage,
        Supplier<Double> range,
        boolean supportsAngleMode,
        boolean usesWorldSeveranceShader,
        double chantSlowdownMultiplier,
        ResourceCost resourceCost,
        HunterRank requiredRank,
        int accentColorRgb,
        SpellIncantation incantation
) {
    public int resolveChantTicks() {
        return castType == CastType.INSTANT ? 0 : Math.max(1, chantDurationTicks.get());
    }

    public int resolveReadyHoldTicks() {
        return Math.max(20, maxReadyHoldTicks.get());
    }

    public int resolveCooldownTicks() {
        return Math.max(0, cooldownTicks.get());
    }

    public float resolveDamage() {
        return Math.max(0.0F, baseDamage.get());
    }

    public double resolveRange() {
        return Math.max(0.0, range.get());
    }
}
