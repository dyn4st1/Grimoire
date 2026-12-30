package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.registry.ModBlocks;
import com.grimoire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Phased multi-tick subterranean mega-dungeon builder for D-Rank Abyssal Vein (深渊矿脉) (v0.5.0).
 *
 * Dimensions: Length 448 (Z=0..448) x Width up to 96 (X=-48..48) x Height 72 (Y=24..96).
 * Six distinct interconnected subterranean zones + optional exploration branches:
 *   1. Entry Camp            (Z =   0.. 48) — Safe lantern-lit staging deck (built synchronously on entry)
 *   2. Abandoned Mining Deck (Z =  48..130) — Rails, timber frames, East/West ore & chest branches, Gate 1 @ Z=128
 *   3. Crystalbone Gorge     (Z = 130..235) — Deep abyssal chasm (Y=30..92), suspended bridge, giant crystal spires, Gate 2 @ Z=232
 *   4. Gravity Anomaly Zone  (Z = 235..320) — Floating basalt islands, glowing fissures, side ore ledges, Gate 3 @ Z=318
 *   5. Ancient Forge         (Z = 320..375) — Lost-civilization sanctuary hall with magma-lit forge pillars & hidden alcove
 *   6. Heart of the Vein     (Z = 375..445) — Octagonal crystal Boss cathedral + 3 Resonance Pillar pedestals + Victory Altar @ Z=438
 *
 * Strictly NEVER builds the entire 448-block dungeon in a single server tick!
 * Entry Camp (Z=0..48) builds synchronously (~2ms) for instant safe spawn; remaining slices
 * stream smoothly across server ticks within a strict <= 4ms per-tick CPU budget.
 */
public final class AbyssalVeinBuilder {
    public static final int FLOOR_Y = 64;
    public static final int MIN_Y = 26;
    public static final int MAX_Y = 92;
    public static final int TOTAL_LENGTH = 448;

    public static final int ENTRY_SYNC_END_Z = 48;
    public static final int GATE_1_Z = 128;  // Mining Deck -> Crystalbone Gorge
    public static final int GATE_2_Z = 232;  // Crystalbone Gorge -> Gravity Anomaly Zone
    public static final int GATE_3_Z = 318;  // Gravity Anomaly Zone -> Ancient Forge
    public static final int BOSS_TRIGGER_Z = 374;
    public static final int BOSS_CENTER_Z = 410;
    public static final int VICTORY_GATE_Z = 432;
    public static final int RETURN_ALTAR_Z = 438;

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final long PER_TICK_BUDGET_NANOS = 4_000_000L; // 4.0ms strict per-tick CPU cap!
    private static final int MAX_SLICES_PER_TICK = 6;

    private AbyssalVeinBuilder() {}

    /**
     * Ensures Entry Camp is ready immediately for safe teleport, schedules phased multi-tick building
     * for the rest of the 448-block cavern on first visit (or structure upgrade), and re-seals gates
     * + applies daily ore regeneration rules on repeat visits!
     */
    public static void prepareForEntry(ServerLevel level) {
        DungeonArenaSavedData data = DungeonArenaSavedData.get(level);
        long overworldTime = level.getServer().overworld().getGameTime();

        boolean needsRebuild = !data.isInitialArenaBuilt()
                || data.getStructureVersion() < DungeonArenaSavedData.CURRENT_D_STRUCTURE_VERSION
                || !verifyIntegrity(level);

        if (needsRebuild) {
            if (data.getBuiltZCursor() < ENTRY_SYNC_END_Z) {
                buildRange(level, 0, ENTRY_SYNC_END_Z, data);
                data.setBuiltZCursor(ENTRY_SYNC_END_Z);
            }
            data.tryResetOresIfCooledDown(overworldTime);
            GrimoireMod.LOGGER.info("Abyssal Vein phased generation queued from Z={} to Z={} (v{}).",
                    data.getBuiltZCursor(), TOTAL_LENGTH, DungeonArenaSavedData.CURRENT_D_STRUCTURE_VERSION);
        } else {
            // Fast repeat-entry reuse: re-seal gates, reset victory altar, and regenerate ores ONLY after 1 in-game day!
            sealGate(level, GATE_1_Z);
            sealGate(level, GATE_2_Z);
            sealGate(level, GATE_3_Z);
            sealGate(level, VICTORY_GATE_Z);
            resetVictoryAltar(level);
            if (data.tryResetOresIfCooledDown(overworldTime)) {
                placeAllOreVeinsAndChests(level, data, true);
                GrimoireMod.LOGGER.info("Abyssal Vein daily crystal ore regeneration applied.");
            }
        }
    }

    /**
     * Advances phased multi-tick construction by a few Z-slices within the <= 4ms budget.
     * Returns true while more slices remain to be built; false when fully complete.
     */
    public static boolean tickPhasedBuild(ServerLevel level) {
        return stepBuild(level, PER_TICK_BUDGET_NANOS, MAX_SLICES_PER_TICK);
    }

    public static boolean stepBuild(ServerLevel level, long budgetNanos, int maxSlices) {
        DungeonArenaSavedData data = DungeonArenaSavedData.get(level);
        if (data.isInitialArenaBuilt() && data.getStructureVersion() >= DungeonArenaSavedData.CURRENT_D_STRUCTURE_VERSION) {
            return false;
        }
        int cursor = Math.max(ENTRY_SYNC_END_Z, data.getBuiltZCursor());
        if (cursor >= TOTAL_LENGTH) {
            finalizeStructure(level, data);
            return false;
        }

        long startNanos = System.nanoTime();
        int built = 0;
        while (cursor < TOTAL_LENGTH && built < maxSlices) {
            buildSlice(level, cursor, data);
            cursor++;
            built++;
            if (System.nanoTime() - startNanos >= budgetNanos) {
                break;
            }
        }
        data.setBuiltZCursor(cursor);

        if (cursor >= TOTAL_LENGTH) {
            finalizeStructure(level, data);
            return false;
        }
        return true;
    }

    public static boolean isFullyBuilt(ServerLevel level) {
        DungeonArenaSavedData data = DungeonArenaSavedData.get(level);
        return data.isInitialArenaBuilt()
                && data.getStructureVersion() >= DungeonArenaSavedData.CURRENT_D_STRUCTURE_VERSION;
    }

    private static void finalizeStructure(ServerLevel level, DungeonArenaSavedData data) {
        sealGate(level, GATE_1_Z);
        sealGate(level, GATE_2_Z);
        sealGate(level, GATE_3_Z);
        sealGate(level, VICTORY_GATE_Z);
        placeAllOreVeinsAndChests(level, data, false);
        resetVictoryAltar(level);
        data.markInitialArenaBuilt(DungeonArenaSavedData.CURRENT_D_STRUCTURE_VERSION);
        GrimoireMod.LOGGER.info("Abyssal Vein (448-block D-rank cavern) finished phased construction!");
    }

    private static boolean verifyIntegrity(ServerLevel level) {
        BlockPos[] checks = {
                new BlockPos(0, FLOOR_Y, 8),
                new BlockPos(0, FLOOR_Y, 90),
                new BlockPos(0, FLOOR_Y, 180),
                new BlockPos(0, FLOOR_Y, 275),
                new BlockPos(0, FLOOR_Y, 345),
                new BlockPos(0, FLOOR_Y, BOSS_CENTER_Z)
        };
        for (BlockPos p : checks) {
            if (level.getBlockState(p).isAir()) return false;
        }
        return true;
    }

    private static void buildRange(ServerLevel level, int zStart, int zEndExclusive, DungeonArenaSavedData data) {
        for (int z = zStart; z < zEndExclusive; z++) {
            buildSlice(level, z, data);
        }
    }

    private static void buildSlice(ServerLevel level, int z, DungeonArenaSavedData data) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        if (z < 48) {
            buildEntryCampSlice(level, pos, z);
        } else if (z < 130) {
            buildMiningDeckSlice(level, pos, z);
        } else if (z < 235) {
            buildCrystalboneGorgeSlice(level, pos, z);
        } else if (z < 320) {
            buildGravityAnomalySlice(level, pos, z);
        } else if (z < 375) {
            buildAncientForgeSlice(level, pos, z);
        } else if (z < 448) {
            buildHeartCathedralSlice(level, pos, z);
        }
    }

    // ---- ZONE 1: Entry Camp (Z = 0..48) ----
    private static void buildEntryCampSlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        int halfW = 12;
        int ceilY = 78;
        for (int x = -halfW; x <= halfW; x++) {
            // Solid floor & sub-floor
            set(level, pos, x, FLOOR_Y - 1, z, Blocks.DEEPSLATE);
            Block floor = ((x + z) & 3) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
            set(level, pos, x, FLOOR_Y, z, floor);
            // Vaulted ceiling
            int archLift = Math.max(0, 4 - Math.abs(x) / 3);
            set(level, pos, x, ceilY + archLift, z, Blocks.DEEPSLATE_BRICKS);
            // Side walls & back wall
            boolean isSide = (x == -halfW || x == halfW || z <= 1);
            if (isSide) {
                for (int y = FLOOR_Y + 1; y <= ceilY + archLift; y++) {
                    set(level, pos, x, y, z, (y == FLOOR_Y + 1 || y == ceilY) ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS);
                }
            }
        }
        // Timber camp arches & hanging lanterns every 10 blocks
        if (z > 4 && z % 10 == 0) {
            for (int y = FLOOR_Y + 1; y <= 76; y++) {
                set(level, pos, -11, y, z, Blocks.DARK_OAK_LOG);
                set(level, pos, 11, y, z, Blocks.DARK_OAK_LOG);
            }
            for (int x = -11; x <= 11; x++) set(level, pos, x, 76, z, Blocks.DARK_OAK_PLANKS);
            set(level, pos, -9, FLOOR_Y + 1, z, Blocks.LANTERN);
            set(level, pos, 9, FLOOR_Y + 1, z, Blocks.LANTERN);
            set(level, pos, 0, 75, z, Blocks.LANTERN);
        }
        if (z == 12) {
            set(level, pos, -8, FLOOR_Y + 1, z, Blocks.CRAFTING_TABLE);
            set(level, pos, -7, FLOOR_Y + 1, z, Blocks.BARREL);
            set(level, pos, 8, FLOOR_Y + 1, z, Blocks.BARREL);
        }
    }

    // ---- ZONE 2: Abandoned Mining Deck (Z = 48..130) + East/West Ore Branches ----
    private static void buildMiningDeckSlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        boolean inBranch = (z >= 72 && z <= 104);
        int halfW = inBranch ? 36 : 15;
        int ceilY = 79;

        for (int x = -halfW; x <= halfW; x++) {
            boolean sideBranch = Math.abs(x) > 15;
            if (sideBranch && (z < 76 || z > 100)) continue;

            set(level, pos, x, FLOOR_Y - 1, z, Blocks.DEEPSLATE);
            Block fl = (Math.abs(x) <= 3 && !sideBranch) ? Blocks.COBBLED_DEEPSLATE
                    : (((x * 7 + z * 3) & 7) == 0 ? Blocks.CALCITE : Blocks.DEEPSLATE_BRICKS);
            set(level, pos, x, FLOOR_Y, z, fl);

            int localCeil = sideBranch ? 72 : (ceilY + Math.max(0, 3 - Math.abs(x) / 5));
            set(level, pos, x, localCeil, z, Blocks.DEEPSLATE);

            boolean wall = (Math.abs(x) == halfW)
                    || (sideBranch && (z == 76 || z == 100))
                    || (!inBranch && Math.abs(x) == 15);
            if (wall) {
                for (int y = FLOOR_Y + 1; y <= localCeil; y++) {
                    Block wb = ((x + y + z) % 11 == 0) ? Blocks.AMETHYST_BLOCK : Blocks.DEEPSLATE_BRICKS;
                    set(level, pos, x, y, z, wb);
                }
            }
        }
        // Abandoned iron mine rails along the gallery edges
        if (z % 2 == 0) {
            set(level, pos, -5, FLOOR_Y + 1, z, Blocks.RAIL);
            set(level, pos, 5, FLOOR_Y + 1, z, Blocks.RAIL);
        }
        // Mine support ribs + lanterns
        if (z % 12 == 0) {
            for (int y = FLOOR_Y + 1; y <= 76; y++) {
                set(level, pos, -12, y, z, Blocks.SPRUCE_LOG);
                set(level, pos, 12, y, z, Blocks.SPRUCE_LOG);
            }
            for (int x = -12; x <= 12; x++) set(level, pos, x, 76, z, Blocks.SPRUCE_PLANKS);
            set(level, pos, -11, FLOOR_Y + 4, z, Blocks.LANTERN);
            set(level, pos, 11, FLOOR_Y + 4, z, Blocks.LANTERN);
            set(level, pos, 0, 75, z, Blocks.SEA_LANTERN);
        }
        if (inBranch && z == 88) {
            set(level, pos, -26, FLOOR_Y + 1, z, Blocks.LANTERN);
            set(level, pos, 26, FLOOR_Y + 1, z, Blocks.LANTERN);
        }
    }

    // ---- ZONE 3: Crystalbone Gorge (Z = 130..235, Deep Vertical Chasm Y=30..92!) ----
    private static void buildCrystalboneGorgeSlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        int gorgeHalfW = 42;
        int chasmFloorY = 30;
        int vaultY = 91;

        // Deep subterranean canyon floor & glowing fissures (sparse columns for crisp perf!)
        for (int x = -gorgeHalfW; x <= gorgeHalfW; x += 2) {
            Block base = (Math.abs(x) <= 8 && (z % 5 == 0)) ? Blocks.CRYING_OBSIDIAN : Blocks.DEEPSLATE;
            set(level, pos, x, chasmFloorY, z, base);
            set(level, pos, x + 1, chasmFloorY, z, Blocks.DEEPSLATE);
        }
        // Canyon vertical rock cliff walls at X = ±42 (full 60-block vertical dramatic scale!)
        if (z % 2 == 0) {
            for (int y = chasmFloorY; y <= vaultY; y += 2) {
                Block wall = (y % 12 == 0) ? Blocks.AMETHYST_BLOCK : Blocks.DEEPSLATE;
                set(level, pos, -gorgeHalfW, y, z, wall);
                set(level, pos, -gorgeHalfW, y + 1, z, wall);
                set(level, pos, gorgeHalfW, y, z, wall);
                set(level, pos, gorgeHalfW, y + 1, z, wall);
            }
        }
        // High vaulted dark crystal roof overhead
        for (int x = -gorgeHalfW; x <= gorgeHalfW; x += 3) {
            int roofH = vaultY - Math.abs(x) / 6;
            set(level, pos, x, roofH, z, (x % 9 == 0 && z % 9 == 0) ? Blocks.SHROOMLIGHT : Blocks.DEEPSLATE);
        }

        // Main ancient stone suspension bridge (X = -6..6 at Y = 64) + side crystal balconies
        int bridgeHalfW = (z >= 165 && z <= 198) ? 18 : 6;
        for (int x = -bridgeHalfW; x <= bridgeHalfW; x++) {
            set(level, pos, x, FLOOR_Y - 1, z, Blocks.POLISHED_DEEPSLATE);
            set(level, pos, x, FLOOR_Y, z, (Math.abs(x) == bridgeHalfW) ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE_TILES);
            if (Math.abs(x) == bridgeHalfW && z % 3 != 0) {
                set(level, pos, x, FLOOR_Y + 1, z, Blocks.DEEPSLATE_BRICK_WALL);
            }
        }
        // Bridge support piers plunging into the gorge & glowing crystal lanterns
        if (z % 16 == 0) {
            for (int y = chasmFloorY + 1; y < FLOOR_Y; y++) {
                set(level, pos, -6, y, z, Blocks.DEEPSLATE_BRICKS);
                set(level, pos, 6, y, z, Blocks.DEEPSLATE_BRICKS);
            }
            set(level, pos, -6, FLOOR_Y + 2, z, Blocks.SOUL_LANTERN);
            set(level, pos, 6, FLOOR_Y + 2, z, Blocks.SOUL_LANTERN);
        }

        // Towering crystalline spires rising from the abyss (Y=30 -> Y=78) for unmistakable vertical parallax!
        if (z % 18 == 6) {
            int side = ((z / 18) % 2 == 0) ? 1 : -1;
            int sx = side * 24;
            for (int y = chasmFloorY; y <= 78; y++) {
                int r = y < 50 ? 2 : (y < 68 ? 1 : 0);
                for (int dx = -r; dx <= r; dx++) {
                    Block crystal = (y > 62) ? Blocks.AMETHYST_BLOCK
                            : ((y + dx) % 3 == 0 ? Blocks.BUDDING_AMETHYST : Blocks.CALCITE);
                    set(level, pos, sx + dx, y, z, crystal);
                }
            }
            set(level, pos, sx, 79, z, Blocks.SEA_LANTERN);
        }
    }

    // ---- ZONE 4: Gravity Anomaly Zone (Z = 235..320) ----
    private static void buildGravityAnomalySlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        int halfW = 34;
        // Core continuous floating obsidian/amethyst causeway (X = -5..5, prevents unfair softlocks!)
        for (int x = -5; x <= 5; x++) {
            set(level, pos, x, FLOOR_Y - 1, z, Blocks.OBSIDIAN);
            Block fl = (Math.abs(x) == 5) ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE_BRICKS;
            set(level, pos, x, FLOOR_Y, z, fl);
        }
        // Combat arena floating island platform around Z = 264..294
        if (z >= 264 && z <= 294) {
            for (int x = -16; x <= 16; x++) {
                set(level, pos, x, FLOOR_Y - 1, z, Blocks.DEEPSLATE);
                set(level, pos, x, FLOOR_Y, z, ((x + z) % 5 == 0) ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE);
            }
        }
        // Levitating fractured crystal chunks overhead & flanking the void for dramatic Gravity feel!
        if (z % 14 == 4) {
            for (int side = -1; side <= 1; side += 2) {
                int ix = side * 18;
                int iy = FLOOR_Y + 3 + (z % 6);
                for (int dx = -3; dx <= 3; dx++) {
                    set(level, pos, ix + dx, iy, z, Blocks.POLISHED_BLACKSTONE);
                    set(level, pos, ix + dx, iy - 1, z, Blocks.AMETHYST_BLOCK);
                }
                set(level, pos, ix, iy + 1, z, Blocks.SOUL_LANTERN);
            }
            set(level, pos, -5, FLOOR_Y + 2, z, Blocks.SOUL_LANTERN);
            set(level, pos, 5, FLOOR_Y + 2, z, Blocks.SOUL_LANTERN);
        }
        // Distant outer cavern walls & high glowing ceiling nodes
        if (z % 3 == 0) {
            for (int y = 44; y <= 90; y += 3) {
                set(level, pos, -halfW, y, z, Blocks.BLACKSTONE);
                set(level, pos, halfW, y, z, Blocks.BLACKSTONE);
            }
            set(level, pos, 0, 88, z, (z % 12 == 0) ? Blocks.SEA_LANTERN : Blocks.OBSIDIAN);
        }
    }

    // ---- ZONE 5: Ancient Forge Sanctuary (Z = 320..375) ----
    private static void buildAncientForgeSlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        boolean alcove = (z >= 340 && z <= 358);
        int minX = -18;
        int maxX = alcove ? 28 : 18;
        int ceilY = 84;

        for (int x = minX; x <= maxX; x++) {
            set(level, pos, x, FLOOR_Y - 1, z, Blocks.BLACKSTONE);
            Block fl = (Math.abs(x) <= 2) ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
            set(level, pos, x, FLOOR_Y, z, fl);
            set(level, pos, x, ceilY, z, Blocks.POLISHED_BLACKSTONE);
            if (x == minX || x == maxX) {
                for (int y = FLOOR_Y + 1; y <= ceilY; y++) {
                    set(level, pos, x, y, z, (y % 6 == 0) ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                }
            }
        }
        // Grand forge columns glowing with magma & shroomlight
        if (z % 11 == 0) {
            for (int side = -1; side <= 1; side += 2) {
                int px = side * 12;
                for (int y = FLOOR_Y + 1; y <= ceilY - 1; y++) {
                    Block blk = (y == FLOOR_Y + 4 || y == FLOOR_Y + 10) ? Blocks.SHROOMLIGHT
                            : (y == FLOOR_Y + 2 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS);
                    set(level, pos, px, y, z, blk);
                }
            }
            set(level, pos, 0, ceilY - 1, z, Blocks.SHROOMLIGHT);
        }
    }

    // ---- ZONE 6: Heart of the Vein — Octagonal D+ Boss Cathedral (Z = 375..448) ----
    private static void buildHeartCathedralSlice(ServerLevel level, BlockPos.MutableBlockPos pos, int z) {
        int dz = z - BOSS_CENTER_Z;
        int halfW;
        if (z >= 432) {
            halfW = 10; // Victory Return Altar sanctum
        } else {
            // Octagonal grand cathedral radius 26
            halfW = Math.max(12, Math.min(26, 36 - Math.abs(dz)));
        }
        int ceilY = (z >= 432) ? 78 : 90;

        for (int x = -halfW; x <= halfW; x++) {
            set(level, pos, x, FLOOR_Y - 1, z, Blocks.OBSIDIAN);
            boolean ring = (x * x + dz * dz >= 100 && x * x + dz * dz <= 125);
            Block fl = ring ? Blocks.AMETHYST_BLOCK
                    : (((x + z) & 3) == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.DEEPSLATE_TILES);
            set(level, pos, x, FLOOR_Y, z, fl);

            int domeY = ceilY - Math.abs(x) / 6;
            set(level, pos, x, domeY, z, (Math.abs(x) <= 2 && z % 8 == 0) ? Blocks.SEA_LANTERN : Blocks.POLISHED_BLACKSTONE);

            if (Math.abs(x) == halfW || z >= 446) {
                for (int y = FLOOR_Y + 1; y <= domeY; y++) {
                    Block wb = (y == FLOOR_Y + 6 || y == FLOOR_Y + 14) ? Blocks.AMETHYST_BLOCK : Blocks.DEEPSLATE_BRICKS;
                    set(level, pos, x, y, z, wb);
                }
            }
        }
        if (z % 10 == 0 && z < 432) {
            set(level, pos, -(halfW - 2), FLOOR_Y + 1, z, Blocks.SEA_LANTERN);
            set(level, pos, (halfW - 2), FLOOR_Y + 1, z, Blocks.SEA_LANTERN);
        }
        // Highlight the 3 Resonance Pillar Pedestals (matches HeartOfTheVeinEntity offsets (-10,-7), (+10,-7), (0,+10))
        if (z == BOSS_CENTER_Z - 7) {
            markPedestal(level, pos, -10, z);
            markPedestal(level, pos, 10, z);
        } else if (z == BOSS_CENTER_Z + 10) {
            markPedestal(level, pos, 0, z);
        }
    }

    private static void markPedestal(ServerLevel level, BlockPos.MutableBlockPos pos, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, pos, cx + dx, FLOOR_Y, cz + dz,
                        (dx == 0 && dz == 0) ? Blocks.SEA_LANTERN : Blocks.CRYING_OBSIDIAN);
            }
        }
    }

    /** Places all real mineable crystal ore clusters & hidden exploration chests. */
    private static void placeAllOreVeinsAndChests(ServerLevel level, DungeonArenaSavedData data, boolean skipChests) {
        BlockState abyssalOre = ModBlocks.ABYSSAL_CRYSTAL_ORE.get().defaultBlockState();
        BlockState gravityOre = ModBlocks.GRAVITY_CRYSTAL_ORE.get().defaultBlockState();

        // Curated high-visibility mineable ore nodes across Mining Branches, Gorge Balconies, Gravity Islands, & Forge Alcove
        List<BlockPos> abyssalNodes = List.of(
                new BlockPos(-30, FLOOR_Y + 1, 82), new BlockPos(-31, FLOOR_Y + 2, 83),
                new BlockPos(-30, FLOOR_Y + 1, 94), new BlockPos(30, FLOOR_Y + 1, 82),
                new BlockPos(31, FLOOR_Y + 2, 83),  new BlockPos(30, FLOOR_Y + 1, 94),
                new BlockPos(-14, FLOOR_Y + 1, 174), new BlockPos(14, FLOOR_Y + 1, 186)
        );
        List<BlockPos> gravityNodes = List.of(
                new BlockPos(-33, FLOOR_Y + 1, 88), new BlockPos(33, FLOOR_Y + 1, 88),
                new BlockPos(-15, FLOOR_Y + 1, 188), new BlockPos(15, FLOOR_Y + 1, 174),
                new BlockPos(-13, FLOOR_Y + 1, 276), new BlockPos(13, FLOOR_Y + 1, 282),
                new BlockPos(24, FLOOR_Y + 1, 346),  new BlockPos(25, FLOOR_Y + 2, 348)
        );

        for (BlockPos p : abyssalNodes) {
            if (!data.isOreMined(p.asLong())) {
                level.setBlock(p, abyssalOre, FLAGS);
            }
        }
        for (BlockPos p : gravityNodes) {
            if (!data.isOreMined(p.asLong())) {
                level.setBlock(p, gravityOre, FLAGS);
            }
        }

        if (!skipChests) {
            placeLootChest(level, new BlockPos(-34, FLOOR_Y + 1, 90), 2, 1);
            placeLootChest(level, new BlockPos(34, FLOOR_Y + 1, 90), 2, 1);
            placeLootChest(level, new BlockPos(25, FLOOR_Y + 1, 352), 3, 2);
        }
    }

    private static void placeLootChest(ServerLevel level, BlockPos pos, int crystals, int potions) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), FLAGS);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity chest) {
            chest.clearContent();
            chest.setItem(0, new ItemStack(ModItems.FALLEN_REALM_CRYSTAL.get(), crystals));
            chest.setItem(1, new ItemStack(ModItems.RECOVERY_POTION.get(), potions));
            chest.setItem(2, new ItemStack(ModItems.GRAVITY_CRYSTAL.get(), 1));
            chest.setChanged();
        }
    }

    public static void sealGate(ServerLevel level, int gateZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -8; x <= 8; x++) {
            for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 7; y++) {
                set(level, pos, x, y, gateZ, (x % 2 == 0) ? Blocks.IRON_BARS : Blocks.AMETHYST_BLOCK);
            }
        }
    }

    public static void openGate(ServerLevel level, int gateZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -8; x <= 8; x++) {
            for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 7; y++) {
                set(level, pos, x, y, gateZ, Blocks.AIR);
            }
        }
    }

    public static void resetVictoryAltar(ServerLevel level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(level, pos, dx, FLOOR_Y, RETURN_ALTAR_Z + dz, Blocks.POLISHED_BLACKSTONE);
            }
        }
        set(level, pos, 0, FLOOR_Y + 1, RETURN_ALTAR_Z, Blocks.AIR);
    }

    public static void activateVictoryAltar(ServerLevel level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean center = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                set(level, pos, dx, FLOOR_Y, RETURN_ALTAR_Z + dz, center ? Blocks.SEA_LANTERN : Blocks.AMETHYST_BLOCK);
            }
        }
        set(level, pos, 0, FLOOR_Y + 1, RETURN_ALTAR_Z, Blocks.BEACON);
    }

    private static void set(ServerLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z, Block block) {
        set(level, pos, x, y, z, block.defaultBlockState());
    }

    private static void set(ServerLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z, BlockState state) {
        pos.set(x, y, z);
        if (!level.getBlockState(pos).equals(state)) {
            level.setBlock(pos, state, FLAGS);
        }
    }
}
