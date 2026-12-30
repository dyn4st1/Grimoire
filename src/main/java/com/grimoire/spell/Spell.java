package com.grimoire.spell;

import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Base abstraction for spells inscribed within the Grimoire (v0.4.0 universal framework).
 */
public interface Spell {
    SpellDefinition getDefinition();

    default ResourceLocation getId() {
        return getDefinition().id();
    }

    default String getTranslationKey() {
        return getDefinition().translationKey();
    }

    default MagicAttribute getAttribute() {
        return getDefinition().attribute();
    }

    default CastType getCastType() {
        return getDefinition().castType();
    }

    default int getChantDurationTicks() {
        return getDefinition().resolveChantTicks();
    }

    default int getMaxReadyHoldTicks() {
        return getDefinition().resolveReadyHoldTicks();
    }

    default int getCooldownTicks() {
        return getDefinition().resolveCooldownTicks();
    }

    default boolean supportsAngleMode() {
        return getDefinition().supportsAngleMode();
    }

    default ResourceCost getResourceCost() {
        return getDefinition().resourceCost();
    }

    /**
     * Executes the authoritative server-side effect of the spell at the locked casting frame.
     */
    void executeServer(
            ServerPlayer caster,
            int castId,
            float lockedYaw,
            float lockedPitch,
            SeveranceAngle angle,
            int clientViewDistanceChunks
    );
}
