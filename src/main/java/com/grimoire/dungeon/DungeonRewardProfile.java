package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterProfile.PendingItemReward;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Data-driven, configurable reward specification for a dungeon or promotion trial (v0.5.0).
 * Dynamically reads configurable Fallen Realm Crystal currency counts from ServerConfig.
 */
public record DungeonRewardProfile(
        @Nullable ResourceLocation firstClearSpellId,
        int firstClearBaseXp,
        IntSupplier firstClearCrystalCount,
        List<PendingItemReward> firstClearMaterialItems,
        int repeatClearBaseXp,
        IntSupplier repeatClearCrystalCount,
        List<PendingItemReward> repeatClearMaterialItems
) {
    private static final ResourceLocation CRYSTAL_ID = GrimoireMod.id("fallen_realm_crystal");

    public int resolveFirstClearXp() {
        return Math.max(0, (int) Math.round(firstClearBaseXp * ServerConfig.dungeonRewardXpScale()));
    }

    public int resolveRepeatClearXp() {
        return Math.max(0, (int) Math.round(repeatClearBaseXp * ServerConfig.dungeonRewardXpScale()));
    }

    public List<PendingItemReward> firstClearItems() {
        List<PendingItemReward> list = new ArrayList<>();
        int c = firstClearCrystalCount.getAsInt();
        if (c > 0) list.add(new PendingItemReward(CRYSTAL_ID, c));
        list.addAll(firstClearMaterialItems);
        return list;
    }

    public List<PendingItemReward> repeatClearItems() {
        List<PendingItemReward> list = new ArrayList<>();
        int c = repeatClearCrystalCount.getAsInt();
        if (c > 0) list.add(new PendingItemReward(CRYSTAL_ID, c));
        list.addAll(repeatClearMaterialItems);
        return list;
    }
}
