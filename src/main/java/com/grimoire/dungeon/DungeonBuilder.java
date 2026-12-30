package com.grimoire.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import static com.grimoire.dungeon.DungeonDefinition.*;

/**
 * Shared parametric dungeon arena builder with incremental local reset (v0.4.1).
 *
 * - First visit to a dungeon dimension: constructs the full finite arena & barriers once,
 *   recording completion in DungeonArenaSavedData (and skipping unchanged blocks).
 * - Repeat visits: reuses the existing static architecture completely and performs a fast (<2ms)
 *   local reset of ONLY the 3 gates, victory altar, fragile foliage/cobwebs, and fire braziers!
 */
public final class DungeonBuilder {
    private static final int BARRIER_MIN_X = -(HALF_WIDTH + 2);
    private static final int BARRIER_MAX_X = HALF_WIDTH + 2;
    private static final int BARRIER_MIN_Z = -3;
    private static final int BARRIER_MAX_Z = MAX_Z + 3;

    private DungeonBuilder() {}

    /**
     * Entry point called on every dungeon start (v0.5.0 Bug Fix #3):
     * Verifies both structure version and key structural integrity checkpoints; rebuilds cleanly if
     * outdated or damaged, otherwise performs a fast (<2ms) local reset of dynamic props & gates.
     */
    public static void ensureBuiltAndReset(ServerLevel level, DungeonDefinition def) {
        DungeonArenaSavedData saved = DungeonArenaSavedData.get(level);
        boolean versionOk = saved.isInitialArenaBuilt()
                && saved.getStructureVersion() == DungeonArenaSavedData.CURRENT_E_STRUCTURE_VERSION;
        if (!versionOk || !isStructureIntact(level)) {
            buildFullArena(level, def);
            saved.markInitialArenaBuilt(DungeonArenaSavedData.CURRENT_E_STRUCTURE_VERSION);
        } else {
            resetDynamicElements(level, def);
        }
    }

    /** Verifies key floor & boundary checkpoints across all 5 linear zones to detect structural damage. */
    private static boolean isStructureIntact(ServerLevel level) {
        int[] checkZ = { 6, 28, 56, 88, RETURN_ALTAR_Z };
        for (int z : checkZ) {
            if (level.getBlockState(new BlockPos(0, FLOOR_Y, z)).isAir()) {
                return false;
            }
        }
        return !level.getBlockState(new BlockPos(BARRIER_MIN_X, FLOOR_Y + 2, 10)).isAir()
                && !level.getBlockState(new BlockPos(BARRIER_MAX_X, FLOOR_Y + 2, 10)).isAir();
    }

    /** Backwards-compatible alias forwarding to ensureBuiltAndReset. */
    public static void buildOrReset(ServerLevel level, DungeonDefinition def) {
        ensureBuiltAndReset(level, def);
    }

    /**
     * Fast local reset (<2ms) for repeat entries: resets ONLY gates, victory altar, fragile props, and braziers!
     */
    public static void resetDynamicElements(ServerLevel level, DungeonDefinition def) {
        // Touch the finite arena corridor chunks (x=-16..15, z=0..112) so entity sections are accessible immediately
        for (int cz = 0; cz <= 7; cz++) {
            level.getChunk(-1, cz);
            level.getChunk(0, cz);
        }
        DungeonPalette p = def.palette();
        BlockState trim = p.trimBlock().get().defaultBlockState();
        BlockState light = p.lightBlock().get().defaultBlockState();
        BlockState accent = p.fragileAccent().get().defaultBlockState();

        // Reseal all 3 gates & deactivate Zone E altar
        buildGate(level, def, GATE_1_Z, true);
        buildGate(level, def, GATE_2_Z, true);
        buildGate(level, def, GATE_3_Z, true);
        buildVictoryAltar(level, trim, light, false);

        // Restore fragile cuttable props (leaves, cobwebs) and extinguishable fire braziers
        if (p.hasDeadTrees()) {
            int[][] trees = {{-5, 25}, {5, 36}, {-5, 56}, {5, 66}, {-7, 86}, {7, 92}};
            for (int[] t : trees) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        setIfDifferent(level, new BlockPos(t[0] + dx, FLOOR_Y + 4, t[1] + dz), accent);
                    }
                }
                setIfDifferent(level, new BlockPos(t[0], FLOOR_Y + 5, t[1]), accent);
            }
            setIfDifferent(level, new BlockPos(-2, FLOOR_Y + 1, 28), Blocks.COBWEB.defaultBlockState());
            setIfDifferent(level, new BlockPos(3, FLOOR_Y + 1, 58), Blocks.COBWEB.defaultBlockState());
        }
        if (p.hasMineRails()) {
            setIfDifferent(level, new BlockPos(2, FLOOR_Y + 1, 31), Blocks.COBWEB.defaultBlockState());
            setIfDifferent(level, new BlockPos(-2, FLOOR_Y + 1, 61), Blocks.COBWEB.defaultBlockState());
        }
        if (p.hasFireBraziers()) {
            int[][] braziers = {{-4, 24}, {4, 24}, {-4, 54}, {4, 54}, {-6, 84}, {6, 84}, {-6, 94}, {6, 94}};
            BlockState litCampfire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
            for (int[] b : braziers) {
                setIfDifferent(level, new BlockPos(b[0], FLOOR_Y + 2, b[1]), litCampfire);
            }
            setIfDifferent(level, new BlockPos(0, FLOOR_Y + 1, 30), Blocks.FIRE.defaultBlockState());
            setIfDifferent(level, new BlockPos(0, FLOOR_Y + 1, 60), Blocks.FIRE.defaultBlockState());
        }
    }

    private static void buildFullArena(ServerLevel level, DungeonDefinition def) {
        DungeonPalette p = def.palette();
        BlockState floor1 = p.floorPrimary().get().defaultBlockState();
        BlockState floor2 = p.floorSecondary().get().defaultBlockState();
        BlockState wall = p.wallPrimary().get().defaultBlockState();
        BlockState pillar = p.pillarBlock().get().defaultBlockState();
        BlockState trim = p.trimBlock().get().defaultBlockState();
        BlockState light = p.lightBlock().get().defaultBlockState();
        BlockState accent = p.fragileAccent().get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState barrier = Blocks.BARRIER.defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int z = BARRIER_MIN_Z; z <= BARRIER_MAX_Z; z++) {
            for (int x = BARRIER_MIN_X; x <= BARRIER_MAX_X; x++) {
                boolean isOuterBoundary = (x == BARRIER_MIN_X || x == BARRIER_MAX_X
                        || z == BARRIER_MIN_Z || z == BARRIER_MAX_Z);

                if (isOuterBoundary) {
                    for (int y = FLOOR_Y - 1; y <= CEILING_Y; y++) {
                        pos.set(x, y, z);
                        setIfDifferent(level, pos, barrier);
                    }
                    continue;
                }

                for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 14; y++) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, air, 2);
                    }
                }
                pos.set(x, CEILING_Y, z);
                setIfDifferent(level, pos, barrier);

                if (z < MIN_Z || z > MAX_Z || Math.abs(x) > HALF_WIDTH) {
                    pos.set(x, FLOOR_Y, z); setIfDifferent(level, pos, air);
                    pos.set(x, FLOOR_Y - 1, z); setIfDifferent(level, pos, air);
                    continue;
                }

                boolean isBridge = p.floatingIslands() && isBridgeSection(z);
                int allowedHalfW = isBridge ? 2 : zoneHalfWidth(z);
                if (Math.abs(x) > allowedHalfW) {
                    pos.set(x, FLOOR_Y, z); setIfDifferent(level, pos, air);
                    pos.set(x, FLOOR_Y - 1, z); setIfDifferent(level, pos, air);
                    if (p.floatingIslands()) {
                        pos.set(x, FLOOR_Y - 2, z); setIfDifferent(level, pos, air);
                    }
                    continue;
                }

                pos.set(x, FLOOR_Y - 1, z);
                setIfDifferent(level, pos, trim);
                if (p.floatingIslands() && Math.abs(x) <= Math.max(1, allowedHalfW - 2)) {
                    pos.set(x, FLOOR_Y - 2, z);
                    setIfDifferent(level, pos, wall);
                }

                boolean checker = ((x * 7 + z * 13) & 3) == 0 || Math.abs(x) == allowedHalfW;
                pos.set(x, FLOOR_Y, z);
                setIfDifferent(level, pos, checker ? floor2 : floor1);

                boolean isSideEdge = Math.abs(x) == allowedHalfW;
                boolean isBackOrFront = (z == MIN_Z || z == MAX_Z);
                if (isSideEdge || isBackOrFront) {
                    if (p.floatingIslands()) {
                        if (!isBridge || (z % 3 == 0)) {
                            pos.set(x, FLOOR_Y + 1, z);
                            setIfDifferent(level, pos, trim);
                        }
                    } else {
                        int wallHeight = p.enclosedRoof() ? 7 : 5;
                        for (int dy = 1; dy <= wallHeight; dy++) {
                            pos.set(x, FLOOR_Y + dy, z);
                            boolean isPillarCol = (z % 6 == 0) || isBackOrFront;
                            BlockState chosen = (dy == wallHeight) ? trim : (isPillarCol ? pillar : wall);
                            setIfDifferent(level, pos, chosen);
                        }
                    }
                }

                if (p.enclosedRoof() && Math.abs(x) <= allowedHalfW) {
                    pos.set(x, FLOOR_Y + 8, z);
                    setIfDifferent(level, pos, (z % 5 == 0) ? pillar : wall);
                }
            }
        }

        buildThemeFeatures(level, def, pillar, trim, light, accent);
        buildGate(level, def, GATE_1_Z, true);
        buildGate(level, def, GATE_2_Z, true);
        buildGate(level, def, GATE_3_Z, true);
        buildSpawnSanctuary(level, pillar, trim, light);
        buildVictoryAltar(level, trim, light, false);
    }

    public static void openGate(ServerLevel level, DungeonDefinition def, int gateZ) {
        buildGate(level, def, gateZ, false);
        level.playSound(null, 0.5, FLOOR_Y + 2.0, gateZ + 0.5, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.2F, 0.72F);
    }

    public static void activateVictoryAltar(ServerLevel level, DungeonDefinition def) {
        buildVictoryAltar(level, def.palette().trimBlock().get().defaultBlockState(),
                def.palette().lightBlock().get().defaultBlockState(), true);
        level.playSound(null, 0.5, FLOOR_Y + 2.0, RETURN_ALTAR_Z + 0.5, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 1.15F);
    }

    private static void setIfDifferent(ServerLevel level, BlockPos pos, BlockState target) {
        if (!level.getBlockState(pos).equals(target)) {
            level.setBlock(pos, target, 2);
        }
    }

    private static void buildGate(ServerLevel level, DungeonDefinition def, int gateZ, boolean closed) {
        BlockState pillar = def.palette().pillarBlock().get().defaultBlockState();
        BlockState trim = def.palette().trimBlock().get().defaultBlockState();
        BlockState gate = def.palette().gateBlock().get().defaultBlockState();
        BlockState light = def.palette().lightBlock().get().defaultBlockState();
        BlockState fill = closed ? gate : Blocks.AIR.defaultBlockState();
        BlockState seal = closed ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState();

        int halfW = zoneHalfWidth(gateZ);
        for (int x = -halfW; x <= halfW; x++) {
            for (int dy = 1; dy <= 5; dy++) {
                BlockPos pos = new BlockPos(x, FLOOR_Y + dy, gateZ);
                if (Math.abs(x) >= 3) {
                    setIfDifferent(level, pos, (dy == 5) ? trim : pillar);
                } else if (dy == 5) {
                    setIfDifferent(level, pos, trim);
                } else {
                    setIfDifferent(level, pos, fill);
                }
            }
            for (int dy = 6; dy <= 10; dy++) {
                setIfDifferent(level, new BlockPos(x, FLOOR_Y + dy, gateZ), seal);
            }
        }
        setIfDifferent(level, new BlockPos(-3, FLOOR_Y + 4, gateZ - 1), light);
        setIfDifferent(level, new BlockPos(3, FLOOR_Y + 4, gateZ - 1), light);
    }

    private static void buildSpawnSanctuary(ServerLevel level, BlockState pillar, BlockState trim, BlockState light) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = 4; dz <= 8; dz++) {
                setIfDifferent(level, new BlockPos(dx, FLOOR_Y, dz), trim);
            }
        }
        int[] px = {-4, 4};
        int[] pz = {3, 12};
        for (int x : px) {
            for (int z : pz) {
                for (int dy = 1; dy <= 3; dy++) setIfDifferent(level, new BlockPos(x, FLOOR_Y + dy, z), pillar);
                setIfDifferent(level, new BlockPos(x, FLOOR_Y + 4, z), light);
            }
        }
    }

    private static void buildVictoryAltar(ServerLevel level, BlockState trim, BlockState light, boolean active) {
        BlockState padCore = active ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.LODESTONE.defaultBlockState();
        BlockState padRing = active ? Blocks.GOLD_BLOCK.defaultBlockState() : trim;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean center = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                setIfDifferent(level, new BlockPos(dx, FLOOR_Y, RETURN_ALTAR_Z + dz), center ? padCore : padRing);
            }
        }
        setIfDifferent(level, new BlockPos(0, FLOOR_Y + 1, RETURN_ALTAR_Z),
                active ? Blocks.LIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState());
        int[] corner = {-4, 4};
        for (int cx : corner) {
            for (int cz : corner) {
                for (int dy = 1; dy <= 3; dy++) setIfDifferent(level, new BlockPos(cx, FLOOR_Y + dy, RETURN_ALTAR_Z + cz), trim);
                setIfDifferent(level, new BlockPos(cx, FLOOR_Y + 4, RETURN_ALTAR_Z + cz), light);
            }
        }
    }

    private static void buildThemeFeatures(
            ServerLevel level, DungeonDefinition def,
            BlockState pillar, BlockState trim, BlockState light, BlockState accent
    ) {
        DungeonPalette p = def.palette();

        int[] lightZs = {22, 34, 52, 64, 82, 94};
        for (int z : lightZs) {
            int xEdge = zoneHalfWidth(z) - 1;
            setIfDifferent(level, new BlockPos(-xEdge, FLOOR_Y + 1, z), pillar);
            setIfDifferent(level, new BlockPos(-xEdge, FLOOR_Y + 2, z), light);
            setIfDifferent(level, new BlockPos(xEdge, FLOOR_Y + 1, z), pillar);
            setIfDifferent(level, new BlockPos(xEdge, FLOOR_Y + 2, z), light);
        }

        if (p.hasDeadTrees()) {
            int[][] trees = {{-5, 25}, {5, 36}, {-5, 56}, {5, 66}, {-7, 86}, {7, 92}};
            for (int[] t : trees) {
                for (int dy = 1; dy <= 4; dy++) setIfDifferent(level, new BlockPos(t[0], FLOOR_Y + dy, t[1]), pillar);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        setIfDifferent(level, new BlockPos(t[0] + dx, FLOOR_Y + 4, t[1] + dz), accent);
                    }
                }
                setIfDifferent(level, new BlockPos(t[0], FLOOR_Y + 5, t[1]), accent);
            }
            setIfDifferent(level, new BlockPos(-2, FLOOR_Y + 1, 28), Blocks.COBWEB.defaultBlockState());
            setIfDifferent(level, new BlockPos(3, FLOOR_Y + 1, 58), Blocks.COBWEB.defaultBlockState());
        }

        if (p.hasMineRails()) {
            for (int z = 8; z <= 100; z++) {
                if (z == GATE_1_Z || z == GATE_2_Z || z == GATE_3_Z) continue;
                if (z % 2 == 0 && z < 74) setIfDifferent(level, new BlockPos(-3, FLOOR_Y + 1, z), Blocks.RAIL.defaultBlockState());
            }
            int[] archZs = {24, 38, 54, 68, 86};
            for (int z : archZs) {
                int hw = zoneHalfWidth(z) - 2;
                for (int dy = 1; dy <= 6; dy++) {
                    setIfDifferent(level, new BlockPos(-hw, FLOOR_Y + dy, z), pillar);
                    setIfDifferent(level, new BlockPos(hw, FLOOR_Y + dy, z), pillar);
                }
                for (int x = -hw; x <= hw; x++) setIfDifferent(level, new BlockPos(x, FLOOR_Y + 6, z), Blocks.OAK_PLANKS.defaultBlockState());
                setIfDifferent(level, new BlockPos(0, FLOOR_Y + 5, z), light);
            }
            setIfDifferent(level, new BlockPos(2, FLOOR_Y + 1, 31), Blocks.COBWEB.defaultBlockState());
            setIfDifferent(level, new BlockPos(-2, FLOOR_Y + 1, 61), Blocks.COBWEB.defaultBlockState());
        }

        if (p.hasIceSpires()) {
            int[][] spires = {{-5, 26}, {5, 35}, {-5, 55}, {5, 65}, {-7, 84}, {7, 94}};
            for (int[] s : spires) {
                for (int dy = 1; dy <= 5; dy++) setIfDifferent(level, new BlockPos(s[0], FLOOR_Y + dy, s[1]), pillar);
                setIfDifferent(level, new BlockPos(s[0] + 1, FLOOR_Y + 1, s[1]), Blocks.PACKED_ICE.defaultBlockState());
                setIfDifferent(level, new BlockPos(s[0], FLOOR_Y + 1, s[1] + 1), Blocks.PACKED_ICE.defaultBlockState());
            }
        }

        if (p.hasFireBraziers()) {
            int[][] braziers = {{-4, 24}, {4, 24}, {-4, 54}, {4, 54}, {-6, 84}, {6, 84}, {-6, 94}, {6, 94}};
            for (int[] b : braziers) {
                setIfDifferent(level, new BlockPos(b[0], FLOOR_Y + 1, b[1]), Blocks.CHISELED_SANDSTONE.defaultBlockState());
                setIfDifferent(level, new BlockPos(b[0], FLOOR_Y + 2, b[1]), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
            }
            setIfDifferent(level, new BlockPos(0, FLOOR_Y, 30), Blocks.NETHERRACK.defaultBlockState());
            setIfDifferent(level, new BlockPos(0, FLOOR_Y + 1, 30), Blocks.FIRE.defaultBlockState());
            setIfDifferent(level, new BlockPos(0, FLOOR_Y, 60), Blocks.NETHERRACK.defaultBlockState());
            setIfDifferent(level, new BlockPos(0, FLOOR_Y + 1, 60), Blocks.FIRE.defaultBlockState());
        }

        if (p.floatingIslands()) {
            int[][] obelisks = {{-5, 25}, {5, 36}, {-5, 55}, {5, 65}, {-7, 84}, {7, 94}};
            for (int[] o : obelisks) {
                for (int dy = 1; dy <= 4; dy++) setIfDifferent(level, new BlockPos(o[0], FLOOR_Y + dy, o[1]), pillar);
                setIfDifferent(level, new BlockPos(o[0], FLOOR_Y + 5, o[1]), light);
            }
        }
    }

    private static boolean isBridgeSection(int z) {
        return (z >= 14 && z <= 19) || (z >= 42 && z <= 48) || (z >= 71 && z <= 77) || (z >= 100 && z <= 105);
    }

    private static int zoneHalfWidth(int z) {
        if (z <= ZONE_A_END_Z) return 6;
        if (z >= 75 && z <= 102) return HALF_WIDTH;
        if (z >= 104) return 6;
        return 8;
    }
}
