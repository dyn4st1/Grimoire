package com.grimoire.dungeon;

/**
 * Signature lightweight combat mechanics distinguishing each E+ Dungeon Boss.
 */
public enum BossMechanic {
    ROOT_SNARE,   // 枯木之森: periodic creeping vine slowness pulse + mid-HP spiderling call
    MINE_TREMOR,  // 沉寂矿井: seismic slam shockwave + brief iron-skin guard
    FROST_NOVA,   // 永霜废土: glacial ring chill & crisp knockback burst
    SAND_GUST,    // 黄沙古城: scorching sand-surge dash & brief desert haze
    SKY_SURGE,    // 破碎天境: aerial wind-repulse burst & agile leap
    ABYSSAL_HEART // 深渊矿脉 (D+): 2-phase Heart of the Vein (3 Resonance Pillars -> Gravity/Seismic/Barrage/Bind)
}
