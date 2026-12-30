package com.grimoire.equipment;

import net.minecraft.network.chat.Component;

/**
 * Visual-only player armor/equipment display mode (v0.5.0).
 * Strictly decoupled from actual stats, passives, durability, and cooldowns.
 */
public enum AppearanceMode {
    VANILLA(0, "vanilla"),
    MAGIC(1, "magic"),
    HIDDEN(2, "hidden");

    private final int ordinalId;
    private final String id;

    AppearanceMode(int ordinalId, String id) {
        this.ordinalId = ordinalId;
        this.id = id;
    }

    public int getOrdinalId() {
        return ordinalId;
    }

    public String getId() {
        return id;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.appearance." + id);
    }

    public AppearanceMode next() {
        return switch (this) {
            case VANILLA -> MAGIC;
            case MAGIC -> HIDDEN;
            case HIDDEN -> VANILLA;
        };
    }

    public static AppearanceMode byId(String raw) {
        if (raw == null) return MAGIC;
        for (AppearanceMode m : values()) {
            if (m.id.equalsIgnoreCase(raw) || m.name().equalsIgnoreCase(raw)) {
                return m;
            }
        }
        return MAGIC;
    }

    public static AppearanceMode byOrdinal(int ord) {
        for (AppearanceMode m : values()) {
            if (m.ordinalId == ord) return m;
        }
        return MAGIC;
    }
}
