package com.grimoire.hunter;

/**
 * Extensible rank-promotion rule contract (v0.4.1).
 *
 * Each rank transition (E->D, future D->C, C->B, B->A, A->S) defines independent requirements
 * without hardcoding progression into UI or dungeon code.
 */
public interface PromotionRule {
    HunterRank fromRank();

    HunterRank toRank();

    int requiredDistinctDungeons();

    boolean isTrialUnlocked(HunterProfile profile);

    boolean isPromotionReady(HunterProfile profile);

    /** Concrete v0.4.1 E -> D Promotion Rule: 3 distinct E-rank dungeons + Promotion Trial cleared. */
    PromotionRule E_TO_D = new PromotionRule() {
        @Override public HunterRank fromRank() { return HunterRank.E; }
        @Override public HunterRank toRank() { return HunterRank.D; }
        @Override public int requiredDistinctDungeons() { return 3; }

        @Override
        public boolean isTrialUnlocked(HunterProfile profile) {
            return profile != null
                    && profile.getRank() == HunterRank.E
                    && profile.getDistinctClearedEDungeonCount() >= requiredDistinctDungeons();
        }

        @Override
        public boolean isPromotionReady(HunterProfile profile) {
            return profile != null
                    && profile.getRank() == HunterRank.E
                    && !profile.isFirstPromotionClaimed()
                    && profile.getDistinctClearedEDungeonCount() >= requiredDistinctDungeons()
                    && profile.isPromotionTrialDCompleted();
        }
    };
}
