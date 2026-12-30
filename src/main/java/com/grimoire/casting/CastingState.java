package com.grimoire.casting;

/**
 * Explicit, maintainable casting state machine for World Severance.
 * Authoritative transitions for gameplay (chant validity, cooldown, release, cancellation)
 * live on the server; client mirrors and drives continuous sub-tick visual/audio interpolation.
 */
public enum CastingState {
    IDLE,
    OPENING_BOOK,
    CHANTING,
    DISTORTING,
    READY,
    RELEASING,
    AFTERMATH,
    RECOVERY,
    CANCELLED;

    public boolean isActivelyChanting() {
        return this == OPENING_BOOK || this == CHANTING || this == DISTORTING || this == READY;
    }

    public boolean isPostReleasePresentation() {
        return this == RELEASING || this == AFTERMATH || this == RECOVERY;
    }

    public static CastingState fromOrdinal(int ordinal) {
        CastingState[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return IDLE;
        }
        return values[ordinal];
    }
}
