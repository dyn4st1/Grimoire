package com.grimoire.dungeon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;

/**
 * Per-dimension SavedData tracking arena construction state, structure version for integrity recovery,
 * phased generation progress (for large D-rank dungeons like Abyssal Vein), and per-run ore harvest
 * tracking to prevent infinite ore farming via dungeon reset exploits (v0.5.0).
 */
public final class DungeonArenaSavedData extends SavedData {
    private static final String DATA_NAME = "grimoire_dungeon_arena";
    public static final int CURRENT_E_STRUCTURE_VERSION = 2;
    public static final int CURRENT_D_STRUCTURE_VERSION = 1;

    private boolean initialArenaBuilt = false;
    private int structureVersion = 0;
    private int builtZCursor = 0;
    private long lastOreResetDay = -1L;
    private final Set<Long> minedOrePositions = new HashSet<>();

    public DungeonArenaSavedData() {}

    public static DungeonArenaSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(DungeonArenaSavedData::load, DungeonArenaSavedData::new, DATA_NAME);
    }

    public boolean isInitialArenaBuilt() {
        return initialArenaBuilt;
    }

    public int getStructureVersion() {
        return structureVersion;
    }

    public int getBuiltZCursor() {
        return builtZCursor;
    }

    public void setBuiltZCursor(int zCursor) {
        if (this.builtZCursor != zCursor) {
            this.builtZCursor = zCursor;
            setDirty();
        }
    }

    public void markInitialArenaBuilt(int version) {
        this.initialArenaBuilt = true;
        this.structureVersion = version;
        setDirty();
    }

    public void markInitialArenaBuilt() {
        markInitialArenaBuilt(CURRENT_E_STRUCTURE_VERSION);
    }

    public void invalidateStructure() {
        this.initialArenaBuilt = false;
        this.structureVersion = 0;
        this.builtZCursor = 0;
        this.lastOreResetDay = -1L;
        this.minedOrePositions.clear();
        setDirty();
    }

    // ---- Anti-infinite-mining ore cooldown tracking (Stage D Abyssal Vein) ----

    public boolean isOreMined(long packedPos) {
        return minedOrePositions.contains(packedPos);
    }

    public void markOreMined(long packedPos) {
        if (minedOrePositions.add(packedPos)) {
            setDirty();
        }
    }

    public int getMinedOreCount() {
        return minedOrePositions.size();
    }

    public long getLastOreResetDay() {
        return lastOreResetDay;
    }

    /**
     * Regenerates mined magic ore nodes ONLY when an in-game day (>= 24000 ticks) has passed
     * since the previous ore regeneration, preventing infinite ore farming via rapid exit/re-enter!
     */
    public boolean tryResetOresIfCooledDown(long overworldGameTime) {
        long currentDay = overworldGameTime / 24000L;
        if (lastOreResetDay < 0L || currentDay > lastOreResetDay) {
            lastOreResetDay = currentDay;
            minedOrePositions.clear();
            setDirty();
            return true;
        }
        return false;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        tag.putBoolean("InitialArenaBuilt", initialArenaBuilt);
        tag.putInt("StructureVersion", structureVersion);
        tag.putInt("BuiltZCursor", builtZCursor);
        tag.putLong("LastOreResetDay", lastOreResetDay);
        long[] arr = new long[minedOrePositions.size()];
        int i = 0;
        for (long l : minedOrePositions) arr[i++] = l;
        tag.put("MinedOres", new LongArrayTag(arr));
        return tag;
    }

    public static DungeonArenaSavedData load(CompoundTag tag) {
        DungeonArenaSavedData data = new DungeonArenaSavedData();
        data.initialArenaBuilt = tag.getBoolean("InitialArenaBuilt");
        data.structureVersion = tag.getInt("StructureVersion");
        data.builtZCursor = tag.getInt("BuiltZCursor");
        data.lastOreResetDay = tag.contains("LastOreResetDay") ? tag.getLong("LastOreResetDay") : -1L;
        for (long l : tag.getLongArray("MinedOres")) {
            data.minedOrePositions.add(l);
        }
        return data;
    }
}
