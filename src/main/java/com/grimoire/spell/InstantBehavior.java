package com.grimoire.spell;

/**
 * Concurrency interaction policy when an INSTANT spell is triggered while a CHANTED spell is active.
 */
public enum InstantBehavior {
    /** Standard instant spell (e.g. Wind Gust): does not interrupt an ongoing chant. */
    BLOCK_DURING_CHANT,
    /** Defensive instant spell (e.g. Stone Aegis): may be cast MID-CHANT without resetting or cancelling the chant! */
    ALLOW_DURING_CHANT,
    /** Mobility instant spell (e.g. Flash Step): cleanly cancels any active chant and dashes immediately. */
    INTERRUPT_CHANT
}
