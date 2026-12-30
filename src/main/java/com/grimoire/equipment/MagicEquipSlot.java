package com.grimoire.equipment;

import net.minecraft.network.chat.Component;

/**
 * Four independent Magic Equipment slots, completely separate from vanilla armor slots (v0.5.0).
 */
public enum MagicEquipSlot {
    HEAD(0, "head"),
    CHEST(1, "chest"),
    LEGS(2, "legs"),
    FEET(3, "feet");

    public static final int COUNT = 4;

    private final int index;
    private final String id;

    MagicEquipSlot(int index, String id) {
        this.index = index;
        this.id = id;
    }

    public int getIndex() {
        return index;
    }

    public String getId() {
        return id;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.equip_slot." + id);
    }

    public static MagicEquipSlot byIndex(int idx) {
        for (MagicEquipSlot s : values()) {
            if (s.index == idx) return s;
        }
        return CHEST;
    }
}
