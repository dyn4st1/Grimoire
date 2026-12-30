package com.grimoire.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Server-authoritative gameplay, full-view-distance cutting plane geometry, performance budget,
 * and execution damage configuration (v0.3.0). Automatically synced by Forge to connected clients.
 */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;

    // Casting timing
    public static final ForgeConfigSpec.IntValue CHANT_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue MAX_READY_HOLD_TICKS;
    public static final ForgeConfigSpec.IntValue COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue CHANT_SPEED_REDUCTION;

    // Cutting plane geometry (v0.3.0: dynamic full-view-distance & world-spanning plane)
    public static final ForgeConfigSpec.BooleanValue ADAPT_DISTANCE_TO_VIEW_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue MAX_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue START_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue TOTAL_SPAN;
    public static final ForgeConfigSpec.DoubleValue THICKNESS;

    // Terrain destruction & performance budgets
    public static final ForgeConfigSpec.BooleanValue TERRAIN_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue BLOCK_DROPS;
    public static final ForgeConfigSpec.IntValue MAX_DROP_ENTITIES_PER_CAST;
    public static final ForgeConfigSpec.BooleanValue PROTECT_BLOCK_ENTITIES;
    public static final ForgeConfigSpec.IntValue MAX_BLOCKS_PER_TICK;
    public static final ForgeConfigSpec.DoubleValue MAX_TICK_TIME_BUDGET_MS;
    public static final ForgeConfigSpec.IntValue MAX_TOTAL_BLOCKS_PER_CAST;
    public static final ForgeConfigSpec.DoubleValue TARGET_PROPAGATION_SECONDS;
    public static final ForgeConfigSpec.IntValue MAX_CONCURRENT_TASKS_PER_LEVEL;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_PROTECTED_BLOCKS;

    // Execution damage & target filtering
    public static final ForgeConfigSpec.BooleanValue EXECUTION_MODE;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;
    public static final ForgeConfigSpec.BooleanValue ARMOR_BYPASS;
    public static final ForgeConfigSpec.BooleanValue AFFECT_PLAYERS;
    public static final ForgeConfigSpec.BooleanValue AFFECT_ANIMALS;
    public static final ForgeConfigSpec.BooleanValue AFFECT_HOSTILE_MOBS;
    public static final ForgeConfigSpec.BooleanValue AFFECT_BOSSES;

    // Starter & basic spells (v0.4.0 / v0.4.1)
    public static final ForgeConfigSpec.DoubleValue WIND_GUST_DAMAGE;
    public static final ForgeConfigSpec.IntValue WIND_GUST_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue WIND_GUST_RANGE;
    public static final ForgeConfigSpec.IntValue RIFT_SLASH_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue RIFT_SLASH_DAMAGE;
    public static final ForgeConfigSpec.IntValue RIFT_SLASH_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue RIFT_SLASH_RANGE;

    public static final ForgeConfigSpec.DoubleValue FLASH_STEP_DISTANCE;
    public static final ForgeConfigSpec.IntValue FLASH_STEP_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue VITAL_BREATH_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue VITAL_BREATH_HEAL;
    public static final ForgeConfigSpec.IntValue VITAL_BREATH_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue STONE_AEGIS_SHIELD;
    public static final ForgeConfigSpec.IntValue STONE_AEGIS_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue STONE_AEGIS_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue FROST_RING_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue FROST_RING_RADIUS;
    public static final ForgeConfigSpec.DoubleValue FROST_RING_DAMAGE;
    public static final ForgeConfigSpec.IntValue FROST_RING_SLOW_TICKS;
    public static final ForgeConfigSpec.IntValue FROST_RING_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue EMBER_SIGIL_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue EMBER_SIGIL_RANGE;
    public static final ForgeConfigSpec.DoubleValue EMBER_SIGIL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue EMBER_SIGIL_DAMAGE_PER_SEC;
    public static final ForgeConfigSpec.IntValue EMBER_SIGIL_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue EMBER_SIGIL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue THUNDER_LANCE_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue THUNDER_LANCE_RANGE;
    public static final ForgeConfigSpec.DoubleValue THUNDER_LANCE_DAMAGE;
    public static final ForgeConfigSpec.IntValue THUNDER_LANCE_MAX_PIERCE;
    public static final ForgeConfigSpec.IntValue THUNDER_LANCE_COOLDOWN_TICKS;

    // D-rank spells (v0.5.0 Stage D)
    public static final ForgeConfigSpec.IntValue RIFT_FAULT_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue RIFT_FAULT_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue RIFT_FAULT_RANGE;
    public static final ForgeConfigSpec.IntValue RIFT_FAULT_MAX_PIERCE;
    public static final ForgeConfigSpec.IntValue RIFT_FAULT_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue GRAVITY_ANCHOR_CHANT_TICKS;
    public static final ForgeConfigSpec.DoubleValue GRAVITY_ANCHOR_RADIUS;
    public static final ForgeConfigSpec.DoubleValue GRAVITY_ANCHOR_DAMAGE;
    public static final ForgeConfigSpec.IntValue GRAVITY_ANCHOR_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue GRAVITY_ANCHOR_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue CRYSTAL_BASTION_SHIELD;
    public static final ForgeConfigSpec.IntValue CRYSTAL_BASTION_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue CRYSTAL_BASTION_COOLDOWN_TICKS;

    // Dungeons, Economy & Vanilla Equipment Suppression (v0.4.0 / v0.5.0)
    public static final ForgeConfigSpec.DoubleValue DUNGEON_BOSS_HEALTH_SCALE;
    public static final ForgeConfigSpec.BooleanValue PROTECT_DUNGEON_STRUCTURES;
    public static final ForgeConfigSpec.DoubleValue DUNGEON_REWARD_XP_SCALE;
    public static final ForgeConfigSpec.IntValue E_FIRST_CLEAR_CRYSTALS;
    public static final ForgeConfigSpec.IntValue E_REPEAT_CLEAR_CRYSTALS;
    public static final ForgeConfigSpec.IntValue D_FIRST_CLEAR_CRYSTALS;
    public static final ForgeConfigSpec.IntValue D_REPEAT_CLEAR_CRYSTALS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_DUNGEON_VANILLA_SUPPRESSION;
    public static final ForgeConfigSpec.DoubleValue DUNGEON_VANILLA_EFFECTIVENESS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("World Severance casting timing and movement rules (v0.3.0)").push("casting");
        CHANT_DURATION_TICKS = builder
                .comment("Chanting duration required before World Severance is ready (20 ticks = 1 second). Default: 70 (3.5s)")
                .defineInRange("chantDurationTicks", 70, 20, 400);
        MAX_READY_HOLD_TICKS = builder
                .comment("Maximum time the spell can be held stably in READY state before auto-cancelling. Default: 200 (10.0s)")
                .defineInRange("maxReadyHoldTicks", 200, 20, 1200);
        COOLDOWN_TICKS = builder
                .comment("Cooldown after releasing World Severance in survival/adventure mode (Creative is always 0). Default: 300 (15.0s)")
                .defineInRange("cooldownTicks", 300, 20, 6000);
        CHANT_SPEED_REDUCTION = builder
                .comment("Fraction of movement speed reduced while chanting (0.60 = 60% slower). Default: 0.60")
                .defineInRange("chantSpeedReduction", 0.60, 0.0, 0.90);
        builder.pop();

        builder.comment("3D full-scene cutting plane dimensions (v0.3.0)").push("geometry");
        ADAPT_DISTANCE_TO_VIEW_DISTANCE = builder
                .comment("Dynamically adapt severance distance to player/server effective view distance (clamped by maxDistance and loaded chunks). Default: true")
                .define("adaptDistanceToViewDistance", true);
        MAX_DISTANCE = builder
                .comment("Maximum safety distance ceiling in blocks (used as upper cap when adapting to view distance, or fixed distance when disabled). Default: 256.0")
                .defineInRange("maxDistance", 256.0, 16.0, 512.0);
        START_DISTANCE = builder
                .comment("Minimum distance in front of caster eye where severance starts. Default: 3.0")
                .defineInRange("startDistance", 3.0, 1.0, 16.0);
        TOTAL_SPAN = builder
                .comment("Minimum lateral plane span in blocks (v0.3.0 automatically expands span across visible scene & full world height when <= 0 or smaller than effective distance * 2.4). Default: 512.0")
                .defineInRange("totalSpan", 512.0, 32.0, 1024.0);
        THICKNESS = builder
                .comment("Total thickness of the cutting plane slot in blocks (+/- thickness/2). Default: 3.0")
                .defineInRange("thickness", 3.0, 1.0, 12.0);
        builder.pop();

        builder.comment("Terrain destruction rules and server performance budgets (v0.3.0)").push("terrain");
        TERRAIN_DESTRUCTION = builder
                .comment("Enable permanent 3D world-plane terrain severing. Default: true")
                .define("terrainDestruction", true);
        BLOCK_DROPS = builder
                .comment("Allow severed blocks to drop item entities (disabled by default to prevent lag from massive cuts). Default: false")
                .define("blockDrops", false);
        MAX_DROP_ENTITIES_PER_CAST = builder
                .comment("When blockDrops is enabled, hard cap on how many severed blocks may spawn drops per cast. Default: 128")
                .defineInRange("maxDropEntitiesPerCast", 128, 0, 2048);
        PROTECT_BLOCK_ENTITIES = builder
                .comment("Protect all blocks with BlockEntities (chests, furnaces, beacons, modded machines, etc.). Default: true")
                .define("protectBlockEntities", true);
        MAX_BLOCKS_PER_TICK = builder
                .comment("Maximum actual block removals performed per server tick per task. Default: 2500")
                .defineInRange("maxBlocksPerTick", 2500, 64, 15000);
        MAX_TICK_TIME_BUDGET_MS = builder
                .comment("Maximum wall-clock milliseconds spent on severance block destruction per server tick. Default: 12.0")
                .defineInRange("maxTickTimeBudgetMs", 12.0, 1.0, 40.0);
        MAX_TOTAL_BLOCKS_PER_CAST = builder
                .comment("High-capacity configurable safety ceiling on total destroyed blocks for a single cast. Default: 180000")
                .defineInRange("maxTotalBlocksPerCast", 180000, 1000, 1000000);
        TARGET_PROPAGATION_SECONDS = builder
                .comment("Visual wavefront sweep duration across the visible world (actual terrain finishes cleanly in budgeted batches). Default: 0.65")
                .defineInRange("targetPropagationSeconds", 0.65, 0.20, 3.0);
        MAX_CONCURRENT_TASKS_PER_LEVEL = builder
                .comment("Maximum simultaneous active severance propagation tasks per dimension. Default: 4")
                .defineInRange("maxConcurrentTasksPerLevel", 4, 1, 16);
        EXTRA_PROTECTED_BLOCKS = builder
                .comment("Additional block registry IDs (e.g. 'minecraft:obsidian') protected from World Severance in addition to tag #grimoire:severance_protected.")
                .defineListAllowEmpty("extraProtectedBlocks", List.of(), obj -> obj instanceof String s && s.contains(":"));
        builder.pop();

        builder.comment("Spatial execution damage and target filtering (v0.3.0)").push("damage");
        EXECUTION_MODE = builder
                .comment("Execute all eligible entities intersecting the cutting plane in a single strike, bypassing armor, enchantments, resistance, absorption, shields, and hurt i-frames. Default: true")
                .define("executionMode", true);
        DAMAGE = builder
                .comment("Fallback base damage when executionMode is false (and floor for execution damage calculation). Default: 1000.0")
                .defineInRange("damage", 1000.0, 0.0, 1000000.0);
        ARMOR_BYPASS = builder
                .comment("Whether fallback non-execution damage bypasses armor. Default: true")
                .define("armorBypass", true);
        AFFECT_PLAYERS = builder
                .comment("Whether survival/adventure players can be executed (still respects Creative/Spectator immunity, caster immunity, server PvP, and team friendly-fire). Default: true")
                .define("affectPlayers", true);
        AFFECT_ANIMALS = builder
                .comment("Whether passive animals and neutral mobs can be executed. Default: true")
                .define("affectAnimals", true);
        AFFECT_HOSTILE_MOBS = builder
                .comment("Whether hostile monsters can be executed. Default: true")
                .define("affectHostileMobs", true);
        AFFECT_BOSSES = builder
                .comment("Whether boss entities (Wither, Ender Dragon, modded bosses) can be executed. Default: true")
                .define("affectBosses", true);
        builder.pop();

        builder.comment("Starter spells tuning (v0.4.0: Wind Gust & Rift Slash)").push("starter_spells");
        WIND_GUST_DAMAGE = builder
                .comment("Magic damage dealt by Wind Gust (引风). Default: 4.0")
                .defineInRange("windGustDamage", 4.0, 0.0, 200.0);
        WIND_GUST_COOLDOWN_TICKS = builder
                .comment("Cooldown of Wind Gust in ticks (20 ticks = 1s). Default: 40 (2.0s)")
                .defineInRange("windGustCooldownTicks", 40, 0, 1200);
        WIND_GUST_RANGE = builder
                .comment("Frontal air-blast reach of Wind Gust in blocks. Default: 5.5")
                .defineInRange("windGustRange", 5.5, 2.0, 16.0);
        RIFT_SLASH_CHANT_TICKS = builder
                .comment("Chanting duration of Rift Slash (裂空) in ticks. Default: 24 (1.2s)")
                .defineInRange("riftSlashChantTicks", 24, 5, 200);
        RIFT_SLASH_DAMAGE = builder
                .comment("Piercing spatial damage dealt by Rift Slash (裂空). Default: 10.0")
                .defineInRange("riftSlashDamage", 10.0, 0.0, 500.0);
        RIFT_SLASH_COOLDOWN_TICKS = builder
                .comment("Cooldown of Rift Slash in ticks. Default: 80 (4.0s)")
                .defineInRange("riftSlashCooldownTicks", 80, 0, 2400);
        RIFT_SLASH_RANGE = builder
                .comment("Piercing reach of Rift Slash in blocks. Default: 12.0")
                .defineInRange("riftSlashRange", 12.0, 4.0, 32.0);

        FLASH_STEP_DISTANCE = builder
                .comment("Dash distance of Flash Step (闪步) in blocks. Default: 5.0")
                .defineInRange("flashStepDistance", 5.0, 2.0, 12.0);
        FLASH_STEP_COOLDOWN_TICKS = builder
                .comment("Cooldown of Flash Step in ticks. Default: 80 (4.0s)")
                .defineInRange("flashStepCooldownTicks", 80, 0, 1200);

        VITAL_BREATH_CHANT_TICKS = builder
                .comment("Chanting duration of Vital Breath (生息) in ticks. Default: 30 (1.5s)")
                .defineInRange("vitalBreathChantTicks", 30, 5, 200);
        VITAL_BREATH_HEAL = builder
                .comment("Health restored by Vital Breath. Default: 6.0")
                .defineInRange("vitalBreathHeal", 6.0, 1.0, 100.0);
        VITAL_BREATH_COOLDOWN_TICKS = builder
                .comment("Cooldown of Vital Breath in ticks. Default: 400 (20.0s)")
                .defineInRange("vitalBreathCooldownTicks", 400, 0, 3600);

        STONE_AEGIS_SHIELD = builder
                .comment("Temporary damage absorption shield granted by Stone Aegis (岩障). Default: 6.0")
                .defineInRange("stoneAegisShield", 6.0, 1.0, 100.0);
        STONE_AEGIS_DURATION_TICKS = builder
                .comment("Duration of Stone Aegis barrier in ticks. Default: 100 (5.0s)")
                .defineInRange("stoneAegisDurationTicks", 100, 20, 600);
        STONE_AEGIS_COOLDOWN_TICKS = builder
                .comment("Cooldown of Stone Aegis in ticks. Default: 240 (12.0s)")
                .defineInRange("stoneAegisCooldownTicks", 240, 0, 2400);

        FROST_RING_CHANT_TICKS = builder
                .comment("Chanting duration of Frost Ring (霜环) in ticks. Default: 20 (1.0s)")
                .defineInRange("frostRingChantTicks", 20, 5, 200);
        FROST_RING_RADIUS = builder
                .comment("Effect radius of Frost Ring in blocks. Default: 4.0")
                .defineInRange("frostRingRadius", 4.0, 2.0, 12.0);
        FROST_RING_DAMAGE = builder
                .comment("Magic damage dealt by Frost Ring. Default: 4.0")
                .defineInRange("frostRingDamage", 4.0, 0.0, 100.0);
        FROST_RING_SLOW_TICKS = builder
                .comment("Slowness duration applied by Frost Ring in ticks. Default: 80 (4.0s)")
                .defineInRange("frostRingSlowTicks", 80, 10, 400);
        FROST_RING_COOLDOWN_TICKS = builder
                .comment("Cooldown of Frost Ring in ticks. Default: 160 (8.0s)")
                .defineInRange("frostRingCooldownTicks", 160, 0, 2400);

        EMBER_SIGIL_CHANT_TICKS = builder
                .comment("Chanting duration of Ember Sigil (烬印) in ticks. Default: 20 (1.0s)")
                .defineInRange("emberSigilChantTicks", 20, 5, 200);
        EMBER_SIGIL_RANGE = builder
                .comment("Maximum placement distance of Ember Sigil in blocks. Default: 14.0")
                .defineInRange("emberSigilRange", 14.0, 4.0, 32.0);
        EMBER_SIGIL_RADIUS = builder
                .comment("Ground sigil radius of Ember Sigil in blocks. Default: 3.2")
                .defineInRange("emberSigilRadius", 3.2, 1.5, 8.0);
        EMBER_SIGIL_DAMAGE_PER_SEC = builder
                .comment("Damage per second dealt by Ember Sigil. Default: 2.0")
                .defineInRange("emberSigilDamagePerSec", 2.0, 0.5, 50.0);
        EMBER_SIGIL_DURATION_TICKS = builder
                .comment("Duration of Ember Sigil zone in ticks. Default: 80 (4.0s)")
                .defineInRange("emberSigilDurationTicks", 80, 20, 400);
        EMBER_SIGIL_COOLDOWN_TICKS = builder
                .comment("Cooldown of Ember Sigil in ticks. Default: 160 (8.0s)")
                .defineInRange("emberSigilCooldownTicks", 160, 0, 2400);

        THUNDER_LANCE_CHANT_TICKS = builder
                .comment("Chanting duration of Thunder Lance (雷矢) in ticks. Default: 16 (0.8s)")
                .defineInRange("thunderLanceChantTicks", 16, 4, 200);
        THUNDER_LANCE_RANGE = builder
                .comment("Linear reach of Thunder Lance in blocks. Default: 20.0")
                .defineInRange("thunderLanceRange", 20.0, 6.0, 48.0);
        THUNDER_LANCE_DAMAGE = builder
                .comment("Base magic damage of Thunder Lance. Default: 8.0")
                .defineInRange("thunderLanceDamage", 8.0, 0.0, 200.0);
        THUNDER_LANCE_MAX_PIERCE = builder
                .comment("Maximum enemies pierced by one Thunder Lance bolt. Default: 3")
                .defineInRange("thunderLanceMaxPierce", 3, 1, 12);
        THUNDER_LANCE_COOLDOWN_TICKS = builder
                .comment("Cooldown of Thunder Lance in ticks. Default: 100 (5.0s)")
                .defineInRange("thunderLanceCooldownTicks", 100, 0, 2400);

        RIFT_FAULT_CHANT_TICKS = builder.comment("Rift Fault chant ticks. Default: 36 (1.8s)")
                .defineInRange("riftFaultChantTicks", 36, 10, 120);
        RIFT_FAULT_DAMAGE = builder.comment("Rift Fault base damage. Default: 18.0")
                .defineInRange("riftFaultDamage", 18.0, 2.0, 120.0);
        RIFT_FAULT_RANGE = builder.comment("Rift Fault range in blocks. Default: 18.0")
                .defineInRange("riftFaultRange", 18.0, 6.0, 48.0);
        RIFT_FAULT_MAX_PIERCE = builder.comment("Rift Fault max pierce targets. Default: 3")
                .defineInRange("riftFaultMaxPierce", 3, 1, 12);
        RIFT_FAULT_COOLDOWN_TICKS = builder.comment("Rift Fault cooldown ticks. Default: 120 (6.0s)")
                .defineInRange("riftFaultCooldownTicks", 120, 0, 2400);

        GRAVITY_ANCHOR_CHANT_TICKS = builder.comment("Gravity Anchor chant ticks. Default: 30 (1.5s)")
                .defineInRange("gravityAnchorChantTicks", 30, 10, 120);
        GRAVITY_ANCHOR_RADIUS = builder.comment("Gravity Anchor pull radius. Default: 5.0")
                .defineInRange("gravityAnchorRadius", 5.0, 2.0, 14.0);
        GRAVITY_ANCHOR_DAMAGE = builder.comment("Gravity Anchor implosion damage. Default: 12.0")
                .defineInRange("gravityAnchorDamage", 12.0, 2.0, 100.0);
        GRAVITY_ANCHOR_DURATION_TICKS = builder.comment("Gravity Anchor duration ticks. Default: 60 (3.0s)")
                .defineInRange("gravityAnchorDurationTicks", 60, 20, 200);
        GRAVITY_ANCHOR_COOLDOWN_TICKS = builder.comment("Gravity Anchor cooldown ticks. Default: 240 (12.0s)")
                .defineInRange("gravityAnchorCooldownTicks", 240, 0, 2400);

        CRYSTAL_BASTION_SHIELD = builder.comment("Crystal Bastion temporary shield HP. Default: 12.0")
                .defineInRange("crystalBastionShield", 12.0, 2.0, 60.0);
        CRYSTAL_BASTION_DURATION_TICKS = builder.comment("Crystal Bastion shield duration ticks. Default: 120 (6.0s)")
                .defineInRange("crystalBastionDurationTicks", 120, 20, 400);
        CRYSTAL_BASTION_COOLDOWN_TICKS = builder.comment("Crystal Bastion cooldown ticks. Default: 360 (18.0s)")
                .defineInRange("crystalBastionCooldownTicks", 360, 0, 2400);
        builder.pop();

        builder.comment("Fallen Realm dungeon, economy, and suppression settings (v0.5.0)").push("dungeons");
        DUNGEON_BOSS_HEALTH_SCALE = builder
                .comment("Global multiplier applied to dungeon boss health. Default: 1.0")
                .defineInRange("bossHealthScale", 1.0, 0.5, 5.0);
        PROTECT_DUNGEON_STRUCTURES = builder
                .comment("Prevent Survival/Adventure players from breaking or placing blocks over dungeon architecture. Default: true")
                .define("protectDungeonStructures", true);
        DUNGEON_REWARD_XP_SCALE = builder
                .comment("Multiplier applied to dungeon completion XP rewards. Default: 1.0")
                .defineInRange("rewardXpScale", 1.0, 0.25, 5.0);
        E_FIRST_CLEAR_CRYSTALS = builder
                .comment("Fallen Realm Crystals granted on E-rank dungeon first clear. Default: 5")
                .defineInRange("eFirstClearCrystals", 5, 1, 64);
        E_REPEAT_CLEAR_CRYSTALS = builder
                .comment("Fallen Realm Crystals granted on E-rank dungeon repeat clear. Default: 2")
                .defineInRange("eRepeatClearCrystals", 2, 0, 64);
        D_FIRST_CLEAR_CRYSTALS = builder
                .comment("Fallen Realm Crystals granted on D-rank dungeon first clear. Default: 12")
                .defineInRange("dFirstClearCrystals", 12, 1, 64);
        D_REPEAT_CLEAR_CRYSTALS = builder
                .comment("Fallen Realm Crystals granted on D-rank dungeon repeat clear. Default: 5")
                .defineInRange("dRepeatClearCrystals", 5, 0, 64);
        ENABLE_DUNGEON_VANILLA_SUPPRESSION = builder
                .comment("Suppress uninfused vanilla weapons, bows, armor, toughness, and shields inside Fallen Realm dungeons (100% in Overworld). Default: true")
                .define("enableDungeonVanillaSuppression", true);
        DUNGEON_VANILLA_EFFECTIVENESS = builder
                .comment("Effective fraction of vanilla weapon damage, armor, toughness, and shield block inside dungeons. Default: 0.25 (25%)")
                .defineInRange("dungeonVanillaEffectiveness", 0.25, 0.05, 1.0);
        builder.pop();

        SPEC = builder.build();
    }

    private ServerConfig() {}

    public static int chantDurationTicks() { return SPEC.isLoaded() ? CHANT_DURATION_TICKS.get() : 70; }
    public static int maxReadyHoldTicks() { return SPEC.isLoaded() ? MAX_READY_HOLD_TICKS.get() : 200; }
    public static int cooldownTicks() { return SPEC.isLoaded() ? COOLDOWN_TICKS.get() : 300; }
    public static double chantSpeedReduction() { return SPEC.isLoaded() ? CHANT_SPEED_REDUCTION.get() : 0.60; }

    public static boolean adaptDistanceToViewDistance() { return !SPEC.isLoaded() || ADAPT_DISTANCE_TO_VIEW_DISTANCE.get(); }
    public static double maxDistance() { return SPEC.isLoaded() ? MAX_DISTANCE.get() : 256.0; }
    public static double startDistance() { return SPEC.isLoaded() ? START_DISTANCE.get() : 3.0; }
    public static double totalSpan() { return SPEC.isLoaded() ? TOTAL_SPAN.get() : 512.0; }
    public static double thickness() { return SPEC.isLoaded() ? THICKNESS.get() : 3.0; }

    public static boolean terrainDestruction() { return !SPEC.isLoaded() || TERRAIN_DESTRUCTION.get(); }
    public static boolean blockDrops() { return SPEC.isLoaded() && BLOCK_DROPS.get(); }
    public static int maxDropEntitiesPerCast() { return SPEC.isLoaded() ? MAX_DROP_ENTITIES_PER_CAST.get() : 128; }
    public static boolean protectBlockEntities() { return !SPEC.isLoaded() || PROTECT_BLOCK_ENTITIES.get(); }
    public static int maxBlocksPerTick() { return SPEC.isLoaded() ? MAX_BLOCKS_PER_TICK.get() : 2500; }
    public static double maxTickTimeBudgetMs() { return SPEC.isLoaded() ? MAX_TICK_TIME_BUDGET_MS.get() : 12.0; }
    public static int maxTotalBlocksPerCast() { return SPEC.isLoaded() ? MAX_TOTAL_BLOCKS_PER_CAST.get() : 180000; }
    public static double targetPropagationSeconds() { return SPEC.isLoaded() ? TARGET_PROPAGATION_SECONDS.get() : 0.65; }
    public static int maxConcurrentTasksPerLevel() { return SPEC.isLoaded() ? MAX_CONCURRENT_TASKS_PER_LEVEL.get() : 4; }
    public static List<? extends String> extraProtectedBlocks() { return SPEC.isLoaded() ? EXTRA_PROTECTED_BLOCKS.get() : List.of(); }

    public static boolean executionMode() { return !SPEC.isLoaded() || EXECUTION_MODE.get(); }
    public static float damage() { return SPEC.isLoaded() ? DAMAGE.get().floatValue() : 1000.0F; }
    public static boolean armorBypass() { return !SPEC.isLoaded() || ARMOR_BYPASS.get(); }
    public static boolean affectPlayers() { return !SPEC.isLoaded() || AFFECT_PLAYERS.get(); }
    public static boolean affectAnimals() { return !SPEC.isLoaded() || AFFECT_ANIMALS.get(); }
    public static boolean affectHostileMobs() { return !SPEC.isLoaded() || AFFECT_HOSTILE_MOBS.get(); }
    public static boolean affectBosses() { return !SPEC.isLoaded() || AFFECT_BOSSES.get(); }

    public static float windGustDamage() { return SPEC.isLoaded() ? WIND_GUST_DAMAGE.get().floatValue() : 4.0F; }
    public static int windGustCooldownTicks() { return SPEC.isLoaded() ? WIND_GUST_COOLDOWN_TICKS.get() : 40; }
    public static double windGustRange() { return SPEC.isLoaded() ? WIND_GUST_RANGE.get() : 5.5; }
    public static int riftSlashChantTicks() { return SPEC.isLoaded() ? RIFT_SLASH_CHANT_TICKS.get() : 24; }
    public static float riftSlashDamage() { return SPEC.isLoaded() ? RIFT_SLASH_DAMAGE.get().floatValue() : 10.0F; }
    public static int riftSlashCooldownTicks() { return SPEC.isLoaded() ? RIFT_SLASH_COOLDOWN_TICKS.get() : 80; }
    public static double riftSlashRange() { return SPEC.isLoaded() ? RIFT_SLASH_RANGE.get() : 12.0; }

    public static double flashStepDistance() { return SPEC.isLoaded() ? FLASH_STEP_DISTANCE.get() : 5.0; }
    public static int flashStepCooldownTicks() { return SPEC.isLoaded() ? FLASH_STEP_COOLDOWN_TICKS.get() : 80; }
    public static int vitalBreathChantTicks() { return SPEC.isLoaded() ? VITAL_BREATH_CHANT_TICKS.get() : 30; }
    public static float vitalBreathHeal() { return SPEC.isLoaded() ? VITAL_BREATH_HEAL.get().floatValue() : 6.0F; }
    public static int vitalBreathCooldownTicks() { return SPEC.isLoaded() ? VITAL_BREATH_COOLDOWN_TICKS.get() : 400; }
    public static float stoneAegisShield() { return SPEC.isLoaded() ? STONE_AEGIS_SHIELD.get().floatValue() : 6.0F; }
    public static int stoneAegisDurationTicks() { return SPEC.isLoaded() ? STONE_AEGIS_DURATION_TICKS.get() : 100; }
    public static int stoneAegisCooldownTicks() { return SPEC.isLoaded() ? STONE_AEGIS_COOLDOWN_TICKS.get() : 240; }
    public static int frostRingChantTicks() { return SPEC.isLoaded() ? FROST_RING_CHANT_TICKS.get() : 20; }
    public static double frostRingRadius() { return SPEC.isLoaded() ? FROST_RING_RADIUS.get() : 4.0; }
    public static float frostRingDamage() { return SPEC.isLoaded() ? FROST_RING_DAMAGE.get().floatValue() : 4.0F; }
    public static int frostRingSlowTicks() { return SPEC.isLoaded() ? FROST_RING_SLOW_TICKS.get() : 80; }
    public static int frostRingCooldownTicks() { return SPEC.isLoaded() ? FROST_RING_COOLDOWN_TICKS.get() : 160; }
    public static int emberSigilChantTicks() { return SPEC.isLoaded() ? EMBER_SIGIL_CHANT_TICKS.get() : 20; }
    public static double emberSigilRange() { return SPEC.isLoaded() ? EMBER_SIGIL_RANGE.get() : 14.0; }
    public static double emberSigilRadius() { return SPEC.isLoaded() ? EMBER_SIGIL_RADIUS.get() : 3.2; }
    public static float emberSigilDamagePerSec() { return SPEC.isLoaded() ? EMBER_SIGIL_DAMAGE_PER_SEC.get().floatValue() : 2.0F; }
    public static int emberSigilDurationTicks() { return SPEC.isLoaded() ? EMBER_SIGIL_DURATION_TICKS.get() : 80; }
    public static int emberSigilCooldownTicks() { return SPEC.isLoaded() ? EMBER_SIGIL_COOLDOWN_TICKS.get() : 160; }
    public static int thunderLanceChantTicks() { return SPEC.isLoaded() ? THUNDER_LANCE_CHANT_TICKS.get() : 16; }
    public static double thunderLanceRange() { return SPEC.isLoaded() ? THUNDER_LANCE_RANGE.get() : 20.0; }
    public static float thunderLanceDamage() { return SPEC.isLoaded() ? THUNDER_LANCE_DAMAGE.get().floatValue() : 8.0F; }
    public static int thunderLanceMaxPierce() { return SPEC.isLoaded() ? THUNDER_LANCE_MAX_PIERCE.get() : 3; }
    public static int thunderLanceCooldownTicks() { return SPEC.isLoaded() ? THUNDER_LANCE_COOLDOWN_TICKS.get() : 100; }

    public static int riftFaultChantTicks() { return SPEC.isLoaded() ? RIFT_FAULT_CHANT_TICKS.get() : 36; }
    public static float riftFaultDamage() { return SPEC.isLoaded() ? RIFT_FAULT_DAMAGE.get().floatValue() : 18.0F; }
    public static double riftFaultRange() { return SPEC.isLoaded() ? RIFT_FAULT_RANGE.get() : 18.0; }
    public static int riftFaultMaxPierce() { return SPEC.isLoaded() ? RIFT_FAULT_MAX_PIERCE.get() : 3; }
    public static int riftFaultCooldownTicks() { return SPEC.isLoaded() ? RIFT_FAULT_COOLDOWN_TICKS.get() : 120; }
    public static int gravityAnchorChantTicks() { return SPEC.isLoaded() ? GRAVITY_ANCHOR_CHANT_TICKS.get() : 30; }
    public static double gravityAnchorRadius() { return SPEC.isLoaded() ? GRAVITY_ANCHOR_RADIUS.get() : 5.0; }
    public static float gravityAnchorDamage() { return SPEC.isLoaded() ? GRAVITY_ANCHOR_DAMAGE.get().floatValue() : 12.0F; }
    public static int gravityAnchorDurationTicks() { return SPEC.isLoaded() ? GRAVITY_ANCHOR_DURATION_TICKS.get() : 60; }
    public static int gravityAnchorCooldownTicks() { return SPEC.isLoaded() ? GRAVITY_ANCHOR_COOLDOWN_TICKS.get() : 240; }
    public static float crystalBastionShield() { return SPEC.isLoaded() ? CRYSTAL_BASTION_SHIELD.get().floatValue() : 12.0F; }
    public static int crystalBastionDurationTicks() { return SPEC.isLoaded() ? CRYSTAL_BASTION_DURATION_TICKS.get() : 120; }
    public static int crystalBastionCooldownTicks() { return SPEC.isLoaded() ? CRYSTAL_BASTION_COOLDOWN_TICKS.get() : 360; }

    public static double dungeonBossHealthScale() { return SPEC.isLoaded() ? DUNGEON_BOSS_HEALTH_SCALE.get() : 1.0; }
    public static boolean protectDungeonStructures() { return !SPEC.isLoaded() || PROTECT_DUNGEON_STRUCTURES.get(); }
    public static double dungeonRewardXpScale() { return SPEC.isLoaded() ? DUNGEON_REWARD_XP_SCALE.get() : 1.0; }
    public static int eFirstClearCrystals() { return SPEC.isLoaded() ? E_FIRST_CLEAR_CRYSTALS.get() : 5; }
    public static int eRepeatClearCrystals() { return SPEC.isLoaded() ? E_REPEAT_CLEAR_CRYSTALS.get() : 2; }
    public static int dFirstClearCrystals() { return SPEC.isLoaded() ? D_FIRST_CLEAR_CRYSTALS.get() : 12; }
    public static int dRepeatClearCrystals() { return SPEC.isLoaded() ? D_REPEAT_CLEAR_CRYSTALS.get() : 5; }
    public static boolean enableDungeonVanillaSuppression() { return !SPEC.isLoaded() || ENABLE_DUNGEON_VANILLA_SUPPRESSION.get(); }
    public static double dungeonVanillaEffectiveness() { return SPEC.isLoaded() ? DUNGEON_VANILLA_EFFECTIVENESS.get() : 0.25; }
}
