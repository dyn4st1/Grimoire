package com.grimoire.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Reserved extension SPI for future S+ Divinity / Authority systems and external boss-mod integrations.
 * Intentionally inactive in v0.4.0.
 */
public interface AuthorityHook {
    ResourceLocation getAuthorityId();

    default boolean isUnlocked(ServerPlayer player) {
        return false;
    }
}
