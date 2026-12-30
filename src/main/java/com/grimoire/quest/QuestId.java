package com.grimoire.quest;

import net.minecraft.network.chat.Component;

/**
 * Chapter 1: Hunter Awakening (第一章：猎人觉醒) progression guidance quests (v0.4.1).
 * Guides starter spells (unlocking Flash Step), conquering 3 distinct E-rank dungeons,
 * completing the E -> D Promotion Trial, and ascending to Rank D.
 */
public enum QuestId {
    OBTAIN_GRIMOIRE("obtain_grimoire", 1),
    CAST_WIND_GUST("cast_wind_gust", 2),
    CAST_RIFT_SLASH("cast_rift_slash", 3),
    ENTER_E_DUNGEON("enter_e_dungeon", 4),
    DEFEAT_E_BOSS("defeat_e_boss", 5),
    CLEAR_THREE_E_DUNGEONS("clear_three_e_dungeons", 6),
    COMPLETE_PROMOTION_TRIAL("complete_promotion_trial", 7),
    CLEAR_AND_PROMOTE_D("clear_and_promote_d", 8);

    private final String id;
    private final int order;

    QuestId(String id, int order) {
        this.id = id;
        this.order = order;
    }

    public String getId() {
        return id;
    }

    public int getOrder() {
        return order;
    }

    public Component getTitle() {
        return Component.translatable("grimoire.quest." + id + ".title");
    }

    public Component getDescription() {
        return Component.translatable("grimoire.quest." + id + ".desc");
    }

    public static QuestId byId(String id) {
        if (id == null) return null;
        for (QuestId q : values()) {
            if (q.id.equalsIgnoreCase(id) || q.name().equalsIgnoreCase(id)) {
                return q;
            }
        }
        return null;
    }
}
