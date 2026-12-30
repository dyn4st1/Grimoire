package com.grimoire.dungeon;

import net.minecraft.network.chat.Component;

/**
 * Linear progression stages inside an E-rank Fallen Realm dungeon.
 */
public enum DungeonStage {
    SPAWN_READY("spawn_ready"),
    STAGE_1("stage_1"),
    STAGE_2("stage_2"),
    BOSS("boss"),
    COMPLETED("completed");

    private final String id;

    DungeonStage(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public Component getDisplayName() {
        return Component.translatable("grimoire.dungeon.stage." + id);
    }

    public static DungeonStage fromOrdinal(int ord) {
        DungeonStage[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : SPAWN_READY;
    }
}
