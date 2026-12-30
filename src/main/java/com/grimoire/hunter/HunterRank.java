package com.grimoire.hunter;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Canonical six-tier Hunter ranking structure (E -> D -> C -> B -> A -> S).
 * v0.4.0 implements the E -> D promotion flow; C through S remain ready for future dungeon tiers.
 */
public enum HunterRank {
    E("E", 0, 0xB8C0CC),
    D("D", 1, 0x6FD6B8),
    C("C", 2, 0x6DB7FF),
    B("B", 3, 0xB589FF),
    A("A", 4, 0xFFB85C),
    S("S", 5, 0xFFE885);

    private final String code;
    private final int tier;
    private final int colorRgb;

    HunterRank(String code, int tier, int colorRgb) {
        this.code = code;
        this.tier = tier;
        this.colorRgb = colorRgb;
    }

    public String getCode() {
        return code;
    }

    public int getTier() {
        return tier;
    }

    public int getColorRgb() {
        return colorRgb;
    }

    public boolean isAtLeast(HunterRank other) {
        return this.tier >= other.tier;
    }

    @Nullable
    public HunterRank next() {
        int idx = ordinal() + 1;
        HunterRank[] all = values();
        return idx < all.length ? all[idx] : null;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.rank." + code.toLowerCase());
    }

    public static HunterRank byCode(String code) {
        if (code == null) return E;
        for (HunterRank r : values()) {
            if (r.code.equalsIgnoreCase(code) || r.name().equalsIgnoreCase(code)) {
                return r;
            }
        }
        return E;
    }
}
