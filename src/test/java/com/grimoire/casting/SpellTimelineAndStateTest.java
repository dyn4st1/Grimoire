package com.grimoire.casting;

import com.grimoire.config.IncantationLanguage;
import com.grimoire.spell.SeveranceAngle;
import net.minecraft.world.InteractionHand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated verification for v0.3.0 3.5-second (70-tick) choreography timeline,
 * zero-FOV-zoom invariant, trilingual incantation text, and CastingSession authority guards.
 */
class SpellTimelineAndStateTest {

    @Test
    @DisplayName("3.5-second pre-release timeline matches all 5 stages, stable READY hold, and strictly ZERO FOV zoom")
    void preReleaseThreePointFiveSecondTimelineAndZeroFov() {
        // Stage 1 (0.00 - 0.45s): Entering chant — world begins dimming, edge lines, Verse 1 fades in
        SpellTimeline.Snapshot s1 = SpellTimeline.evaluateChanting(0.25F, 3.5F, 0.25F);
        assertEquals(CastingState.OPENING_BOOK, s1.state());
        assertTrue(s1.brightness() < 1.0F && s1.brightness() > 0.85F);
        assertTrue(s1.geometryIntensity() > 0.10F);
        assertTrue(s1.lineReveal()[0] > 0.1F);
        assertEquals(0.0F, s1.lineReveal()[1], 1e-4F);
        assertEquals(0.0F, s1.fovModifierOffset(), 1e-6F, "FOV zoom MUST be completely disabled");

        // Stage 2 (0.45 - 1.20s): Arcane construction — geometric rings unfold, Verse 2 appears
        SpellTimeline.Snapshot s2 = SpellTimeline.evaluateChanting(1.00F, 3.5F, 1.00F);
        assertEquals(CastingState.CHANTING, s2.state());
        assertTrue(s2.geometryIntensity() > 0.55F);
        assertTrue(s2.lineReveal()[0] > 0.99F);
        assertTrue(s2.lineReveal()[1] > 0.2F);
        assertEquals(0.0F, s2.fovModifierOffset(), 1e-6F);

        // Stage 3 (1.20 - 2.10s): Spatial lock — deeper dim, refraction rises, Verse 3 appears
        SpellTimeline.Snapshot s3 = SpellTimeline.evaluateChanting(1.85F, 3.5F, 1.85F);
        assertEquals(CastingState.DISTORTING, s3.state());
        assertTrue(s3.brightness() < s2.brightness());
        assertTrue(s3.distortionStrength() > 0.20F);
        assertTrue(s3.lineReveal()[2] > 0.2F);
        assertEquals(0.0F, s3.slashProgress(), 1e-4F);
        assertEquals(0.0F, s3.fovModifierOffset(), 1e-6F);

        // Stage 4 (2.10 - 3.00s): Spatial instability — directional fissure emerges, Verse 4 appears
        SpellTimeline.Snapshot s4 = SpellTimeline.evaluateChanting(2.75F, 3.5F, 2.75F);
        assertEquals(CastingState.DISTORTING, s4.state());
        assertTrue(s4.slashProgress() > 0.15F);
        assertTrue(s4.lineReveal()[3] > 0.5F);
        assertEquals(0.0F, s4.fovModifierOffset(), 1e-6F);

        // Stage 5 (3.00 - 3.50s): Final poise — near-silence, geometry locked at 1.0
        SpellTimeline.Snapshot s5 = SpellTimeline.evaluateChanting(3.45F, 3.5F, 3.45F);
        assertTrue(s5.ambientAudioGain() < 0.02F);
        assertEquals(1.0F, s5.geometryIntensity(), 1e-4F);
        assertEquals(0.0F, s5.fovModifierOffset(), 1e-6F);

        // READY hold (>= 3.50s): stays stably in READY without replaying chant animation
        SpellTimeline.Snapshot r1 = SpellTimeline.evaluateChanting(3.60F, 3.5F, 3.60F);
        SpellTimeline.Snapshot r2 = SpellTimeline.evaluateChanting(5.50F, 3.5F, 5.50F);
        assertEquals(CastingState.READY, r1.state());
        assertEquals(CastingState.READY, r2.state());
        assertEquals(0.0F, r2.ambientAudioGain(), 1e-4F);
        assertEquals(1.0F, r2.geometryIntensity(), 1e-4F);
        assertArrayEquals(new float[]{1, 1, 1, 1}, r2.lineReveal(), 1e-4F);
        assertEquals(0.0F, r2.fovModifierOffset(), 1e-6F);
    }

    @Test
    @DisplayName("Post-release timeline executes directional displacement, dissolution, zero FOV zoom, and clean recovery")
    void postReleaseTimelineDisplacementAndRecovery() {
        SpellTimeline.Snapshot pF = SpellTimeline.evaluateRelease(0.06F, 1.0F);
        assertEquals(CastingState.RELEASING, pF.state());
        assertTrue(pF.slashProgress() > 1.0F);
        assertTrue(pF.displacementStrength() >= 0.015F && pF.displacementStrength() <= 0.032F);
        assertTrue(pF.brightness() <= 1.25F);
        assertEquals(0.0F, pF.fovModifierOffset(), 1e-6F);

        SpellTimeline.Snapshot pGEnd = SpellTimeline.evaluateRelease(0.62F, 1.0F);
        assertEquals(CastingState.AFTERMATH, pGEnd.state());
        assertTrue(pGEnd.displacementStrength() < pF.displacementStrength());
        assertTrue(pGEnd.impactProgress() > 0.90F);
        assertEquals(0.0F, pGEnd.fovModifierOffset(), 1e-6F);

        SpellTimeline.Snapshot done = SpellTimeline.evaluateRelease(2.25F, 1.0F);
        assertEquals(CastingState.IDLE, done.state());
        assertEquals(1.0F, done.saturation(), 1e-4F);
        assertEquals(1.0F, done.brightness(), 1e-4F);
        assertEquals(1.0F, done.ambientAudioGain(), 1e-4F);
        assertEquals(0.0F, done.geometryIntensity(), 1e-4F);
        assertEquals(0.0F, done.fovModifierOffset(), 1e-6F);
        assertFalse(done.requiresPostProcessing());
    }

    @Test
    @DisplayName("Trilingual incantation system provides exact ZH, JA, and EN verses independently of game locale")
    void trilingualIncantationExactVerses() {
        assertArrayEquals(
                new String[]{"银穹垂幕。", "万籁归寂。", "远近无界。", "一线断界！"},
                IncantationLanguage.ZH.getLines()
        );
        assertArrayEquals(
                new String[]{"銀の帳。", "万象よ、静まれ。", "遠近は消え、", "世界を断て。"},
                IncantationLanguage.JA.getLines()
        );
        assertArrayEquals(
                new String[]{"Silver veil.", "All falls silent.", "Distance dissolves.", "World, divide."},
                IncantationLanguage.EN.getLines()
        );
        assertEquals(IncantationLanguage.JA, IncantationLanguage.ZH.next());
        assertEquals(IncantationLanguage.EN, IncantationLanguage.JA.next());
        assertEquals(IncantationLanguage.ZH, IncantationLanguage.EN.next());
    }

    @Test
    @DisplayName("CastingSession enforces 70-tick (3.5s) duration, READY hold window, and single-release idempotency")
    void castingSessionSeventyTickValidation() {
        CastingSession session = new CastingSession(
                1,
                UUID.randomUUID(),
                null,
                InteractionHand.MAIN_HAND,
                0,
                1000L,
                70,
                200,
                SeveranceAngle.RIGHT_DIAGONAL
        );

        assertFalse(session.isReady(1069L), "Must not be ready at 69 ticks");
        assertTrue(session.isReady(1070L), "Must become ready at 70 ticks (3.5s)");

        session.updateState(1070L);
        assertEquals(CastingState.READY, session.getState());
        assertFalse(session.isReadyTimedOut(1270L));
        assertTrue(session.isReadyTimedOut(1271L));

        assertTrue(session.tryMarkReleased());
        assertFalse(session.tryMarkReleased(), "Duplicate release must be rejected");
    }
}
