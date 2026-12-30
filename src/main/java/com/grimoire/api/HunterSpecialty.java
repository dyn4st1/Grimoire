package com.grimoire.api;

import net.minecraft.network.chat.Component;

/**
 * Reserved five hunter class specializations for future versions beyond v0.4.0.
 */
public enum HunterSpecialty {
    NONE("none"),
    VANGUARD("vanguard"),
    ARCANE_WEAVER("arcane_weaver"),
    RIFT_BLADE("rift_blade"),
    WARDEN("warden"),
    CHRONOMANCER("chronomancer");

    private final String id;

    HunterSpecialty(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.specialty." + id);
    }

    public static HunterSpecialty byId(String id) {
        if (id == null) return NONE;
        for (HunterSpecialty s : values()) {
            if (s.id.equalsIgnoreCase(id) || s.name().equalsIgnoreCase(id)) {
                return s;
            }
        }
        return NONE;
    }
}
