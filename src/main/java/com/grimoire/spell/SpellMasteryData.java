package com.grimoire.spell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Independent per-spell mastery XP, proficiency levels (Lv.1..Lv.5), and research unlocks (v0.5.0).
 *
 * Mastery thresholds (cumulative XP):
 * - Lv.1 入门:   0 XP
 * - Lv.2 熟练: 100 XP
 * - Lv.3 掌控: 250 XP
 * - Lv.4 精通: 500 XP
 * - Lv.5 极致: 800 XP
 */
public final class SpellMasteryData {
    public static final int MAX_LEVEL = 5;
    public static final int[] LEVEL_XP_THRESHOLDS = { 0, 100, 250, 500, 800 };

    private final Map<ResourceLocation, Integer> spellXp = new LinkedHashMap<>();
    private final Set<ResourceLocation> researchedBlueprints = new LinkedHashSet<>();

    public SpellMasteryData() {}

    public int getXp(ResourceLocation spellId) {
        if (spellId == null) return 0;
        return Math.max(0, spellXp.getOrDefault(spellId, 0));
    }

    public int getLevel(ResourceLocation spellId) {
        return levelForXp(getXp(spellId));
    }

    public static int levelForXp(int xp) {
        int clamped = Math.max(0, xp);
        int level = 1;
        for (int i = LEVEL_XP_THRESHOLDS.length - 1; i >= 0; i--) {
            if (clamped >= LEVEL_XP_THRESHOLDS[i]) {
                level = i + 1;
                break;
            }
        }
        return level;
    }

    public static int xpForLevel(int level) {
        int idx = Math.max(0, Math.min(LEVEL_XP_THRESHOLDS.length - 1, level - 1));
        return LEVEL_XP_THRESHOLDS[idx];
    }

    public int getXpToNextLevel(ResourceLocation spellId) {
        int lvl = getLevel(spellId);
        if (lvl >= MAX_LEVEL) return 0;
        return Math.max(0, LEVEL_XP_THRESHOLDS[lvl] - getXp(spellId));
    }

    /**
     * Adds XP to a spell capped at Lv.5 max XP (800). Returns true if any XP was added.
     */
    public boolean addXp(ResourceLocation spellId, int delta) {
        if (spellId == null || delta <= 0) return false;
        int maxXp = LEVEL_XP_THRESHOLDS[MAX_LEVEL - 1];
        int current = getXp(spellId);
        if (current >= maxXp) return false;
        int updated = Math.min(maxXp, current + delta);
        spellXp.put(spellId, updated);
        return updated > current;
    }

    public void setXp(ResourceLocation spellId, int xp) {
        if (spellId == null) return;
        int maxXp = LEVEL_XP_THRESHOLDS[MAX_LEVEL - 1];
        spellXp.put(spellId, Math.max(0, Math.min(maxXp, xp)));
    }

    public Map<ResourceLocation, Integer> getAllXp() {
        return Collections.unmodifiableMap(spellXp);
    }

    public boolean hasResearched(ResourceLocation id) {
        return id != null && researchedBlueprints.contains(id);
    }

    public boolean markResearched(ResourceLocation id) {
        return id != null && researchedBlueprints.add(id);
    }

    public Set<ResourceLocation> getResearchedBlueprints() {
        return Collections.unmodifiableSet(researchedBlueprints);
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        CompoundTag xpTag = new CompoundTag();
        for (var e : spellXp.entrySet()) {
            if (e.getValue() > 0) {
                xpTag.putInt(e.getKey().toString(), e.getValue());
            }
        }
        tag.put("SpellXp", xpTag);

        ListTag resTag = new ListTag();
        for (ResourceLocation id : researchedBlueprints) {
            resTag.add(StringTag.valueOf(id.toString()));
        }
        tag.put("Researched", resTag);
        return tag;
    }

    public static SpellMasteryData fromNbt(CompoundTag tag) {
        SpellMasteryData data = new SpellMasteryData();
        if (tag == null || tag.isEmpty()) return data;

        CompoundTag xpTag = tag.getCompound("SpellXp");
        int maxXp = LEVEL_XP_THRESHOLDS[MAX_LEVEL - 1];
        for (String key : xpTag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            int val = xpTag.getInt(key);
            if (id != null && val > 0) {
                data.spellXp.put(id, Math.min(maxXp, val));
            }
        }

        ListTag resTag = tag.getList("Researched", Tag.TAG_STRING);
        for (int i = 0; i < resTag.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(resTag.getString(i));
            if (id != null) data.researchedBlueprints.add(id);
        }
        return data;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(spellXp.size());
        for (var e : spellXp.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeVarInt(e.getValue());
        }
        buf.writeVarInt(researchedBlueprints.size());
        for (ResourceLocation id : researchedBlueprints) {
            buf.writeResourceLocation(id);
        }
    }

    public static SpellMasteryData decode(FriendlyByteBuf buf) {
        SpellMasteryData data = new SpellMasteryData();
        int n = Math.min(128, Math.max(0, buf.readVarInt()));
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int xp = buf.readVarInt();
            if (xp > 0) data.spellXp.put(id, xp);
        }
        int r = Math.min(128, Math.max(0, buf.readVarInt()));
        for (int i = 0; i < r; i++) {
            data.researchedBlueprints.add(buf.readResourceLocation());
        }
        return data;
    }
}
