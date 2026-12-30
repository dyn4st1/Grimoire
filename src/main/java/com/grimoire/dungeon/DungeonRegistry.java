package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterProfile.PendingItemReward;
import com.grimoire.hunter.HunterRank;
import com.grimoire.registry.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central data-driven registry of all 5 E-rank Fallen Realm dungeons, their spell/item/XP rewards,
 * and the E -> D Promotion Trial configuration (v0.4.1).
 */
public final class DungeonRegistry {
    private static final Map<ResourceLocation, DungeonDefinition> BY_ID = new LinkedHashMap<>();
    private static final Map<ResourceKey<Level>, DungeonDefinition> BY_DIMENSION = new LinkedHashMap<>();

    public static final ResourceLocation CRYSTAL_ID = GrimoireMod.id("fallen_realm_crystal");

    public static final ResourceLocation WITHERED_FOREST_ID = GrimoireMod.id("withered_forest");
    public static final ResourceLocation SILENT_MINE_ID = GrimoireMod.id("silent_mine");
    public static final ResourceLocation PERMAFROST_WASTES_ID = GrimoireMod.id("permafrost_wastes");
    public static final ResourceLocation AMBER_RUINS_ID = GrimoireMod.id("amber_ruins");
    public static final ResourceLocation SHATTERED_SKY_ID = GrimoireMod.id("shattered_sky");
    public static final ResourceLocation ABYSSAL_VEIN_ID = GrimoireMod.id("abyssal_vein");
    public static final ResourceLocation PROMOTION_TRIAL_E_TO_D_ID = GrimoireMod.id("promotion_trial_e_to_d");

    public static final ResourceKey<Level> WITHERED_FOREST_DIM = ResourceKey.create(Registries.DIMENSION, WITHERED_FOREST_ID);
    public static final ResourceKey<Level> SILENT_MINE_DIM = ResourceKey.create(Registries.DIMENSION, SILENT_MINE_ID);
    public static final ResourceKey<Level> PERMAFROST_WASTES_DIM = ResourceKey.create(Registries.DIMENSION, PERMAFROST_WASTES_ID);
    public static final ResourceKey<Level> AMBER_RUINS_DIM = ResourceKey.create(Registries.DIMENSION, AMBER_RUINS_ID);
    public static final ResourceKey<Level> SHATTERED_SKY_DIM = ResourceKey.create(Registries.DIMENSION, SHATTERED_SKY_ID);
    public static final ResourceKey<Level> ABYSSAL_VEIN_DIM = ResourceKey.create(Registries.DIMENSION, ABYSSAL_VEIN_ID);

    private static ResourceLocation mc(String path) {
        return ResourceLocation.tryParse("minecraft:" + path);
    }

    public static final DungeonDefinition WITHERED_FOREST = register(new DungeonDefinition(
            WITHERED_FOREST_ID,
            WITHERED_FOREST_DIM,
            HunterRank.E,
            "grimoire.dungeon.withered_forest.name",
            "grimoire.dungeon.withered_forest.desc",
            "grimoire.dungeon.withered_forest.theme",
            0x6E9A68,
            BossEvent.BossBarColor.GREEN,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.PODZOL, () -> Blocks.MOSSY_COBBLESTONE, () -> Blocks.MOSSY_STONE_BRICKS,
                    () -> Blocks.DARK_OAK_LOG, () -> Blocks.CRACKED_STONE_BRICKS, () -> Blocks.DARK_OAK_FENCE,
                    () -> Blocks.LANTERN, () -> Blocks.DARK_OAK_LEAVES,
                    false, false, false, false, true, false
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.WITHERED_TREANT::get, "grimoire.mob.withered_treant", 18.0, 3.4, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.WITHERED_TREANT::get, "grimoire.mob.hollow_archer", 15.0, 3.0, null, null, 1)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.WITHERED_TREANT::get, "grimoire.mob.withered_treant", 20.0, 3.8, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.WITHERED_TREANT::get, "grimoire.mob.briar_weaver", 16.0, 3.2, null, null, 2)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.WITHERED_TREANT::get, "grimoire.boss.withered_warden",
                    44.0, 4.8, 0.025,
                    null, null, null,
                    BossMechanic.ROOT_SNARE
            ),
            new DungeonRewardProfile(
                    HunterProfile.VITAL_BREATH_ID,
                    65,
                    com.grimoire.config.ServerConfig::eFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("vital_branch"), 4),
                            new PendingItemReward(GrimoireMod.id("spirit_fiber"), 3),
                            new PendingItemReward(GrimoireMod.id("life_core"), 1)
                    ),
                    25,
                    com.grimoire.config.ServerConfig::eRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("vital_branch"), 3),
                            new PendingItemReward(GrimoireMod.id("spirit_fiber"), 2),
                            new PendingItemReward(GrimoireMod.id("life_core"), 1)
                    )
            )
    ));

    public static final DungeonDefinition SILENT_MINE = register(new DungeonDefinition(
            SILENT_MINE_ID,
            SILENT_MINE_DIM,
            HunterRank.E,
            "grimoire.dungeon.silent_mine.name",
            "grimoire.dungeon.silent_mine.desc",
            "grimoire.dungeon.silent_mine.theme",
            0x9A8F82,
            BossEvent.BossBarColor.WHITE,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.COBBLED_DEEPSLATE, () -> Blocks.ANDESITE, () -> Blocks.DEEPSLATE_BRICKS,
                    () -> Blocks.OAK_LOG, () -> Blocks.POLISHED_DEEPSLATE, () -> Blocks.IRON_BARS,
                    () -> Blocks.LANTERN, () -> Blocks.COBWEB,
                    true, false, false, true, false, false
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.ROCK_CRYSTAL_CONSTRUCT::get, "entity.grimoire.rock_crystal_construct", 24.0, 4.2, null, null, 3)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.ROCK_CRYSTAL_CONSTRUCT::get, "entity.grimoire.rock_crystal_construct", 28.0, 4.6, null, null, 4)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.ROCK_CRYSTAL_CONSTRUCT::get, "grimoire.boss.iron_foreman",
                    48.0, 5.4, 0.03,
                    null, null, null,
                    BossMechanic.MINE_TREMOR
            ),
            new DungeonRewardProfile(
                    HunterProfile.STONE_AEGIS_ID,
                    70,
                    com.grimoire.config.ServerConfig::eFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("enchanted_rock_crystal"), 4),
                            new PendingItemReward(GrimoireMod.id("earth_spirit_shard"), 3),
                            new PendingItemReward(GrimoireMod.id("earth_core"), 1)
                    ),
                    28,
                    com.grimoire.config.ServerConfig::eRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("enchanted_rock_crystal"), 3),
                            new PendingItemReward(GrimoireMod.id("earth_spirit_shard"), 2),
                            new PendingItemReward(GrimoireMod.id("earth_core"), 1)
                    )
            )
    ));

    public static final DungeonDefinition PERMAFROST_WASTES = register(new DungeonDefinition(
            PERMAFROST_WASTES_ID,
            PERMAFROST_WASTES_DIM,
            HunterRank.E,
            "grimoire.dungeon.permafrost_wastes.name",
            "grimoire.dungeon.permafrost_wastes.desc",
            "grimoire.dungeon.permafrost_wastes.theme",
            0x8AD8FF,
            BossEvent.BossBarColor.BLUE,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.SNOW_BLOCK, () -> Blocks.PACKED_ICE, () -> Blocks.STONE_BRICKS,
                    () -> Blocks.BLUE_ICE, () -> Blocks.POLISHED_DIORITE, () -> Blocks.IRON_BARS,
                    () -> Blocks.SOUL_LANTERN, () -> Blocks.SPRUCE_LEAVES,
                    false, false, false, false, false, true
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.FROST_CRYSTAL_HOUND::get, "entity.grimoire.frost_crystal_hound", 18.0, 3.6, null, null, 3)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.FROST_CRYSTAL_HOUND::get, "entity.grimoire.frost_crystal_hound", 21.0, 4.0, null, null, 4)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.FROST_CRYSTAL_HOUND::get, "grimoire.boss.frostbone_lord",
                    44.0, 5.0, 0.04,
                    null, null, null,
                    BossMechanic.FROST_NOVA
            ),
            new DungeonRewardProfile(
                    HunterProfile.FROST_RING_ID,
                    75,
                    com.grimoire.config.ServerConfig::eFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("frost_crystal"), 4),
                            new PendingItemReward(GrimoireMod.id("frost_spirit_fragment"), 3),
                            new PendingItemReward(GrimoireMod.id("permafrost_core"), 1)
                    ),
                    30,
                    com.grimoire.config.ServerConfig::eRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("frost_crystal"), 3),
                            new PendingItemReward(GrimoireMod.id("frost_spirit_fragment"), 2),
                            new PendingItemReward(GrimoireMod.id("permafrost_core"), 1)
                    )
            )
    ));

    public static final DungeonDefinition AMBER_RUINS = register(new DungeonDefinition(
            AMBER_RUINS_ID,
            AMBER_RUINS_DIM,
            HunterRank.E,
            "grimoire.dungeon.amber_ruins.name",
            "grimoire.dungeon.amber_ruins.desc",
            "grimoire.dungeon.amber_ruins.theme",
            0xE0AF5E,
            BossEvent.BossBarColor.YELLOW,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.SMOOTH_SANDSTONE, () -> Blocks.CUT_SANDSTONE, () -> Blocks.SANDSTONE,
                    () -> Blocks.CHISELED_SANDSTONE, () -> Blocks.ORANGE_TERRACOTTA, () -> Blocks.SANDSTONE_WALL,
                    () -> Blocks.LANTERN, () -> Blocks.DEAD_BUSH,
                    false, false, true, false, false, false
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.EMBER_SENTINEL::get, "entity.grimoire.ember_sentinel", 20.0, 3.8, null, null, 3)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.EMBER_SENTINEL::get, "entity.grimoire.ember_sentinel", 24.0, 4.2, null, null, 4)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.EMBER_SENTINEL::get, "grimoire.boss.sandstorm_priest",
                    46.0, 5.2, 0.035,
                    null, null, null,
                    BossMechanic.SAND_GUST
            ),
            new DungeonRewardProfile(
                    HunterProfile.EMBER_SIGIL_ID,
                    80,
                    com.grimoire.config.ServerConfig::eFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("molten_ash_sand"), 4),
                            new PendingItemReward(GrimoireMod.id("ember_crystal"), 3),
                            new PendingItemReward(GrimoireMod.id("blazing_core"), 1)
                    ),
                    32,
                    com.grimoire.config.ServerConfig::eRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("molten_ash_sand"), 3),
                            new PendingItemReward(GrimoireMod.id("ember_crystal"), 2),
                            new PendingItemReward(GrimoireMod.id("blazing_core"), 1)
                    )
            )
    ));

    public static final DungeonDefinition SHATTERED_SKY = register(new DungeonDefinition(
            SHATTERED_SKY_ID,
            SHATTERED_SKY_DIM,
            HunterRank.E,
            "grimoire.dungeon.shattered_sky.name",
            "grimoire.dungeon.shattered_sky.desc",
            "grimoire.dungeon.shattered_sky.theme",
            0xBBD7FF,
            BossEvent.BossBarColor.PURPLE,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.QUARTZ_BRICKS, () -> Blocks.SMOOTH_QUARTZ, () -> Blocks.STONE_BRICKS,
                    () -> Blocks.QUARTZ_PILLAR, () -> Blocks.POLISHED_ANDESITE, () -> Blocks.IRON_BARS,
                    () -> Blocks.SEA_LANTERN, () -> Blocks.AZALEA_LEAVES,
                    false, true, false, false, false, false
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.THUNDER_WRAITH::get, "entity.grimoire.thunder_wraith", 19.0, 3.8, null, null, 3)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.THUNDER_WRAITH::get, "entity.grimoire.thunder_wraith", 23.0, 4.2, null, null, 4)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.THUNDER_WRAITH::get, "grimoire.boss.sky_sentinel",
                    48.0, 5.4, 0.04,
                    null, null, null,
                    BossMechanic.SKY_SURGE
            ),
            new DungeonRewardProfile(
                    HunterProfile.THUNDER_LANCE_ID,
                    85,
                    com.grimoire.config.ServerConfig::eFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("thunder_crystal_shard"), 4),
                            new PendingItemReward(GrimoireMod.id("spatial_fragment"), 3),
                            new PendingItemReward(GrimoireMod.id("void_core"), 1)
                    ),
                    35,
                    com.grimoire.config.ServerConfig::eRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("thunder_crystal_shard"), 3),
                            new PendingItemReward(GrimoireMod.id("spatial_fragment"), 2),
                            new PendingItemReward(GrimoireMod.id("void_core"), 1)
                    )
            )
    ));

    /**
     * First complete D-Rank Fallen Realm Mega-Dungeon: Abyssal Vein (深渊矿脉) (v0.5.0).
     * Requires Hunter Rank D to enter (or Creative testing mode).
     */
    public static final DungeonDefinition ABYSSAL_VEIN = register(new DungeonDefinition(
            ABYSSAL_VEIN_ID,
            ABYSSAL_VEIN_DIM,
            HunterRank.D,
            "grimoire.dungeon.abyssal_vein.name",
            "grimoire.dungeon.abyssal_vein.desc",
            "grimoire.dungeon.abyssal_vein.theme",
            0x9D6BFF,
            BossEvent.BossBarColor.PURPLE,
            new DungeonDefinition.DungeonPalette(
                    () -> Blocks.DEEPSLATE_TILES, () -> Blocks.POLISHED_BLACKSTONE, () -> Blocks.DEEPSLATE_BRICKS,
                    () -> Blocks.AMETHYST_BLOCK, () -> Blocks.CRYING_OBSIDIAN, () -> Blocks.IRON_BARS,
                    () -> Blocks.SEA_LANTERN, () -> Blocks.AMETHYST_CLUSTER,
                    true, false, false, true, false, false
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.CRYSTAL_STALKER::get, "entity.grimoire.crystal_stalker", 34.0, 6.0, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.ARCANITE_SHARDCASTER::get, "entity.grimoire.arcanite_shardcaster", 28.0, 4.5, null, null, 2)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.CRYSTAL_STALKER::get, "entity.grimoire.crystal_stalker", 36.0, 6.5, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.ARCANITE_SHARDCASTER::get, "entity.grimoire.arcanite_shardcaster", 30.0, 5.0, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.GRAVITY_WARDEN::get, "entity.grimoire.gravity_warden", 54.0, 8.0, null, null, 1)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.HEART_OF_THE_VEIN::get, "grimoire.boss.heart_of_the_vein",
                    180.0, 9.0, 0.0,
                    null, null, null,
                    BossMechanic.ABYSSAL_HEART
            ),
            new DungeonRewardProfile(
                    null,
                    180,
                    com.grimoire.config.ServerConfig::dFirstClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("heavy_anchor_blueprint"), 1),
                            new PendingItemReward(GrimoireMod.id("vein_core"), 2),
                            new PendingItemReward(GrimoireMod.id("gravity_crystal"), 4),
                            new PendingItemReward(GrimoireMod.id("intermediate_magic_xp_crystal"), 1)
                    ),
                    75,
                    com.grimoire.config.ServerConfig::dRepeatClearCrystals,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("vein_core"), 1),
                            new PendingItemReward(GrimoireMod.id("gravity_crystal"), 3),
                            new PendingItemReward(GrimoireMod.id("intermediate_magic_xp_crystal"), 1)
                    )
            )
    ));

    /**
     * E -> D Promotion Trial definition reusing the Shattered Sky dimension with enhanced
     * coordinated combat waves and the multi-phase Trial Arbiter Boss.
     */
    public static final DungeonDefinition PROMOTION_TRIAL_E_TO_D = new DungeonDefinition(
            PROMOTION_TRIAL_E_TO_D_ID,
            SHATTERED_SKY_DIM,
            HunterRank.E,
            "grimoire.dungeon.promotion_trial.name",
            "grimoire.dungeon.promotion_trial.desc",
            "grimoire.dungeon.promotion_trial.theme",
            0x6FD6B8,
            BossEvent.BossBarColor.PINK,
            SHATTERED_SKY.palette(),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.ROCK_CRYSTAL_CONSTRUCT::get, "grimoire.mob.trial_vanguard", 26.0, 4.4, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.THUNDER_WRAITH::get, "grimoire.mob.trial_marksman", 20.0, 4.0, null, null, 2)
            ),
            List.of(
                    new DungeonDefinition.MobSpec(ModEntities.FROST_CRYSTAL_HOUND::get, "grimoire.mob.trial_frostguard", 22.0, 4.2, null, null, 2),
                    new DungeonDefinition.MobSpec(ModEntities.EMBER_SENTINEL::get, "grimoire.mob.rift_raider", 24.0, 4.2, null, null, 2)
            ),
            new DungeonDefinition.BossSpec(
                    ModEntities.THUNDER_WRAITH::get, "grimoire.boss.trial_arbiter",
                    60.0, 5.8, 0.045,
                    null, null, null,
                    BossMechanic.SKY_SURGE
            ),
            new DungeonRewardProfile(
                    null,
                    120,
                    () -> 8,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("lesser_magic_xp_crystal"), 2),
                            new PendingItemReward(GrimoireMod.id("spatial_fragment"), 3),
                            new PendingItemReward(GrimoireMod.id("void_core"), 1)
                    ),
                    45,
                    () -> 3,
                    List.of(
                            new PendingItemReward(GrimoireMod.id("lesser_magic_xp_crystal"), 1)
                    )
            )
    );

    private DungeonRegistry() {}

    public static DungeonDefinition register(DungeonDefinition definition) {
        BY_ID.put(definition.id(), definition);
        BY_DIMENSION.put(definition.dimensionKey(), definition);
        return definition;
    }

    public static Optional<DungeonDefinition> getById(ResourceLocation id) {
        if (PROMOTION_TRIAL_E_TO_D_ID.equals(id)) {
            return Optional.of(PROMOTION_TRIAL_E_TO_D);
        }
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Optional<DungeonDefinition> getByDimension(ResourceKey<Level> dimension) {
        return Optional.ofNullable(BY_DIMENSION.get(dimension));
    }

    public static boolean isDungeonDimension(ResourceKey<Level> dimension) {
        return BY_DIMENSION.containsKey(dimension);
    }

    public static List<DungeonDefinition> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    public static List<DungeonDefinition> getByRank(HunterRank rank) {
        List<DungeonDefinition> list = new ArrayList<>();
        for (DungeonDefinition def : BY_ID.values()) {
            if (def.rank() == rank) {
                list.add(def);
            }
        }
        return list;
    }
}
