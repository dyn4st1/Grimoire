package com.grimoire.api;

import net.minecraft.network.chat.Component;

/**
 * Canonical magic attributes of the Age of Fallen Realms (陨界纪元).
 * v0.4.1 activates WIND, SPACE, LIFE, EARTH (岩), WATER, FIRE, and LIGHTNING;
 * ICE, LIGHT, and SHADOW remain ready for future tiers.
 */
public enum MagicAttribute {
    WIND("wind", 0x7FE8D8),
    SPACE("space", 0xC6D8FF),
    LIFE("life", 0x76EB94),
    FIRE("fire", 0xFF7B47),
    WATER("water", 0x5EC4FF),
    EARTH("earth", 0xD4A86A),
    LIGHTNING("lightning", 0xFFE66D),
    ICE("ice", 0x9BEBFF),
    LIGHT("light", 0xFFF4B8),
    SHADOW("shadow", 0x9A72D9),
    GRAVITY("gravity", 0xB07CFF);

    private final String id;
    private final int colorRgb;

    MagicAttribute(String id, int colorRgb) {
        this.id = id;
        this.colorRgb = colorRgb;
    }

    public String getId() {
        return id;
    }

    public int getColorRgb() {
        return colorRgb;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.attribute." + id);
    }
}
