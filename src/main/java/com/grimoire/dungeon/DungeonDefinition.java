package com.grimoire.dungeon;

import com.grimoire.hunter.HunterRank;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Data-driven definition for a Fallen Realm dungeon dimension (v0.4.1 with rewards & trial support).
 */
public record DungeonDefinition(
        ResourceLocation id,
        ResourceKey<Level> dimensionKey,
        HunterRank rank,
        String nameKey,
        String descKey,
        String themeKey,
        int accentColorRgb,
        BossEvent.BossBarColor bossBarColor,
        DungeonPalette palette,
        List<MobSpec> stage1Wave,
        List<MobSpec> stage2Wave,
        BossSpec bossSpec,
        DungeonRewardProfile rewards
) {
    public static final int FLOOR_Y = 64;
    public static final int HALF_WIDTH = 10;
    public static final int MIN_Z = 0;
    public static final int MAX_Z = 116;
    public static final int CEILING_Y = 88;

    public static final int ZONE_A_END_Z = 16;
    public static final int GATE_1_Z = 45;
    public static final int GATE_2_Z = 74;
    public static final int GATE_3_Z = 103;
    public static final int RETURN_ALTAR_Z = 110;

    public Component getDisplayName() { return Component.translatable(nameKey); }
    public Component getDescription() { return Component.translatable(descKey); }
    public Component getBossDisplayName() { return Component.translatable(bossSpec.nameKey()); }

    public record DungeonPalette(
            Supplier<Block> floorPrimary,
            Supplier<Block> floorSecondary,
            Supplier<Block> wallPrimary,
            Supplier<Block> pillarBlock,
            Supplier<Block> trimBlock,
            Supplier<Block> gateBlock,
            Supplier<Block> lightBlock,
            Supplier<Block> fragileAccent,
            boolean enclosedRoof,
            boolean floatingIslands,
            boolean hasFireBraziers,
            boolean hasMineRails,
            boolean hasDeadTrees,
            boolean hasIceSpires
    ) {}

    public record MobSpec(
            Supplier<? extends EntityType<? extends Mob>> entityType,
            String customNameKey,
            double maxHealth,
            double attackDamage,
            @Nullable Supplier<Item> mainHandItem,
            @Nullable Supplier<Item> helmetItem,
            int count
    ) {}

    public record BossSpec(
            Supplier<? extends EntityType<? extends Mob>> entityType,
            String nameKey,
            double maxHealth,
            double attackDamage,
            double movementSpeedBonus,
            @Nullable Supplier<Item> mainHandItem,
            @Nullable Supplier<Item> helmetItem,
            @Nullable Supplier<Item> chestplateItem,
            BossMechanic mechanic
    ) {}
}
