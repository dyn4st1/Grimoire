package com.grimoire.casting;

import com.grimoire.spell.SeveranceAngle;
import com.grimoire.spell.WorldSeveranceSpell;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Authoritative server-side record of a single active casting session for one player (v0.4.0 multi-spell).
 * Enforces anti-duplicate-release guards, spell binding, and dimension binding.
 */
public final class CastingSession {
    private final int castId;
    private final UUID playerId;
    private final ResourceLocation spellId;
    private final ResourceKey<Level> dimension;
    private final InteractionHand hand;
    private final int selectedSlot;
    private final long startGameTick;
    private final int requiredChantTicks;
    private final int maxReadyHoldTicks;

    private CastingState state;
    private SeveranceAngle angle;
    private long readyEnteredTick = -1L;
    private boolean released = false;
    private boolean terminated = false;

    public CastingSession(
            int castId,
            UUID playerId,
            ResourceKey<Level> dimension,
            InteractionHand hand,
            int selectedSlot,
            long startGameTick,
            int requiredChantTicks,
            int maxReadyHoldTicks,
            SeveranceAngle initialAngle
    ) {
        this(castId, playerId, WorldSeveranceSpell.ID, dimension, hand, selectedSlot,
                startGameTick, requiredChantTicks, maxReadyHoldTicks, initialAngle);
    }

    public CastingSession(
            int castId,
            UUID playerId,
            ResourceLocation spellId,
            ResourceKey<Level> dimension,
            InteractionHand hand,
            int selectedSlot,
            long startGameTick,
            int requiredChantTicks,
            int maxReadyHoldTicks,
            SeveranceAngle initialAngle
    ) {
        this.castId = castId;
        this.playerId = playerId;
        this.spellId = spellId != null ? spellId : WorldSeveranceSpell.ID;
        this.dimension = dimension;
        this.hand = hand;
        this.selectedSlot = selectedSlot;
        this.startGameTick = startGameTick;
        this.requiredChantTicks = Math.max(1, requiredChantTicks);
        this.maxReadyHoldTicks = Math.max(1, maxReadyHoldTicks);
        this.state = CastingState.OPENING_BOOK;
        this.angle = initialAngle != null ? initialAngle : SeveranceAngle.DEFAULT;
    }

    public int getCastId() { return castId; }
    public UUID getPlayerId() { return playerId; }
    public ResourceLocation getSpellId() { return spellId; }
    public ResourceKey<Level> getDimension() { return dimension; }
    public InteractionHand getHand() { return hand; }
    public int getSelectedSlot() { return selectedSlot; }
    public long getStartGameTick() { return startGameTick; }
    public int getRequiredChantTicks() { return requiredChantTicks; }
    public int getMaxReadyHoldTicks() { return maxReadyHoldTicks; }

    public CastingState getState() { return state; }
    public SeveranceAngle getAngle() { return angle; }
    public void setAngle(SeveranceAngle angle) {
        if (angle != null && !released) {
            this.angle = angle;
        }
    }

    public long getElapsedTicks(long currentTick) {
        return Math.max(0L, currentTick - startGameTick);
    }

    public float getChantProgress(long currentTick) {
        return Math.min(1.0F, (float) getElapsedTicks(currentTick) / (float) requiredChantTicks);
    }

    public boolean isReady(long currentTick) {
        return !released && !terminated && getElapsedTicks(currentTick) >= requiredChantTicks;
    }

    public boolean isReadyTimedOut(long currentTick) {
        if (readyEnteredTick < 0L) return false;
        return (currentTick - readyEnteredTick) > maxReadyHoldTicks;
    }

    /**
     * Advances the authoritative server state based on elapsed game ticks.
     * @return true if the state enum transitioned during this update.
     */
    public boolean updateState(long currentTick) {
        if (released || terminated) return false;
        float progress = getChantProgress(currentTick);
        float canonicalSeconds = progress * SpellTimeline.STAGE_5_END;
        CastingState next = SpellTimeline.stateForChantTime(canonicalSeconds);
        if (next == CastingState.READY && readyEnteredTick < 0L) {
            readyEnteredTick = currentTick;
        }
        if (next != this.state) {
            this.state = next;
            return true;
        }
        return false;
    }

    /** Atomically marks this session as released. Returns false if already released or terminated. */
    public boolean tryMarkReleased() {
        if (released || terminated) {
            return false;
        }
        this.released = true;
        this.terminated = true;
        this.state = CastingState.RELEASING;
        return true;
    }

    public void markCancelled() {
        this.terminated = true;
        this.state = CastingState.CANCELLED;
    }

    public boolean isReleased() { return released; }
    public boolean isTerminated() { return terminated; }
}
