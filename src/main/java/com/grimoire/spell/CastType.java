package com.grimoire.spell;

/**
 * Supported casting execution models in the universal Grimoire casting framework (v0.4.0).
 * INSTANT and CHANTED are active in v0.4.0; CHANNELLED and TOGGLE are reserved for future spells.
 */
public enum CastType {
    INSTANT,
    CHANTED,
    CHANNELLED,
    TOGGLE
}
