package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;

/**
 * Extensible data-driven tags for magic weapons, unsuppressed gear (for third-party mod compat),
 * and Grimoire magic spell damage types (v0.5.0).
 */
public final class ModItemTags {
    public static final TagKey<Item> MAGIC_WEAPONS = TagKey.create(Registries.ITEM, GrimoireMod.id("magic_weapons"));
    public static final TagKey<Item> UNSUPPRESSED_GEAR = TagKey.create(Registries.ITEM, GrimoireMod.id("unsuppressed_gear"));
    public static final TagKey<DamageType> MAGIC_SPELLS = TagKey.create(Registries.DAMAGE_TYPE, GrimoireMod.id("magic_spells"));

    private ModItemTags() {}
}
