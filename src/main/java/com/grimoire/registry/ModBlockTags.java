package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModBlockTags {
    /**
     * Blocks tagged here are strictly protected from World Severance terrain destruction.
     * Extensible via datapacks at data/grimoire/tags/blocks/severance_protected.json.
     */
    public static final TagKey<Block> SEVERANCE_PROTECTED = TagKey.create(
            Registries.BLOCK,
            GrimoireMod.id("severance_protected")
    );

    /**
     * Fragile blocks (leaves, vines, cobwebs, grass) cleanly sliced by Rift Slash without damaging structures.
     */
    public static final TagKey<Block> RIFT_SLASH_BREAKABLE = TagKey.create(
            Registries.BLOCK,
            GrimoireMod.id("rift_slash_breakable")
    );

    private ModBlockTags() {}
}
