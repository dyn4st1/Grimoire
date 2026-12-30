package com.grimoire.casting;

/**
 * Continuous-time choreography evaluator for World Severance (v0.3.0).
 *
 * Canonical 3.50-second (70-tick) chanting choreography with ZERO FOV zoom:
 *   Stage 1 (0.00 - 0.45 s): Entering Chant      (OPENING_BOOK)  — smooth world dimming, TomeHud glow/page-turn, edge lines/ripples, Verse 1
 *   Stage 2 (0.45 - 1.20 s): Arcane Construction (CHANTING)      — delicate concentric geometric rings & spatial arcs unfold, Verse 2
 *   Stage 3 (1.20 - 2.10 s): Spatial Lock        (DISTORTING)    — rings & rails converge onto cutting plane, deeper dimming & refraction, Verse 3
 *   Stage 4 (2.10 - 3.00 s): Spatial Instability (DISTORTING)    — slender directional spatial crack opens, lines tighten into focal pressure, Verse 4
 *   Stage 5 (3.00 - 3.50 s): Final Poise         (DISTORTING->READY) — single hand slowly rises, geometry locks to plane, ambient near-silence
 *   Ready Hold (>= 3.50 s):  Stable Poise        (READY)         — maintains calm aligned poise without looping or restarting animation
 *
 * Post-release choreography:
 *   Release  (0.00 - 0.14 s): RELEASING  — geometry implodes, razor rift spans screen, directional spatial fault displacement
 *   Aftermath(0.14 - 0.65 s): AFTERMATH  — fault snaps back elastically, crack dissolves into silver slivers, brief directional camera recoil
 *   Recovery (0.65 - 2.20 s): RECOVERY   — smooth restoration of brightness, color, ambient audio, and hand/book state
 */
public final class SpellTimeline {
    // V0.3.0 canonical 3.50-second pre-release phase boundaries (seconds)
    public static final float STAGE_1_END = 0.45F; // Entering chant
    public static final float STAGE_2_END = 1.20F; // Arcane construction
    public static final float STAGE_3_END = 2.10F; // Spatial lock
    public static final float STAGE_4_END = 3.00F; // Spatial instability
    public static final float STAGE_5_END = 3.50F; // Final poise -> READY

    // Compatibility aliases
    public static final float PHASE_A_END = STAGE_1_END;
    public static final float PHASE_B_END = STAGE_2_END;
    public static final float PHASE_C_END = STAGE_4_END;
    public static final float PHASE_D_END = STAGE_5_END;

    // Post-release phase boundaries (seconds)
    public static final float PHASE_F_END = 0.14F;
    public static final float PHASE_G_END = 0.65F;
    public static final float PHASE_H_END = 2.20F;

    public static final float CANCEL_RECOVERY_DURATION = 0.50F;

    // Canonical verse start timestamps within the 3.50s chant (seconds)
    public static final float[] VERSE_START_SECONDS = {0.06F, 0.80F, 1.62F, 2.40F};
    public static final float VERSE_FADE_DURATION = 0.36F;

    private SpellTimeline() {}

    /**
     * Immutable evaluated snapshot of all visual, book, geometry, camera, and audio parameters at an instant.
     * Note: fovModifierOffset is strictly 0.0F in v0.3.0 (FOV zoom removed completely).
     */
    public record Snapshot(
            CastingState state,
            // Book HUD & hand animation [0..1]
            float bookLift,
            float bookOpen,
            float pageTurnProgress,
            float runeGlow,
            float bookHoverAmp,
            float[] lineReveal,
            // Post-processing shader parameters
            float saturation,
            float brightness,
            float vignetteStrength,
            float slashProgress,
            float slashWidth,
            float slashGlow,
            float displacementStrength,
            float distortionStrength,
            float impactProgress,
            // V0.3.0 precision geometric ritual shader drivers
            float chantProgress,
            float geometryIntensity,
            // Camera feedback (fovModifierOffset strictly 0.0 in v0.3.0)
            float fovModifierOffset,
            float cameraImpulse,
            // Ambient audio ducking target multiplier [0..1]
            float ambientAudioGain
    ) {
        public static final Snapshot NEUTRAL = new Snapshot(
                CastingState.IDLE,
                0.0F, 0.0F, 0.0F, 0.0F, 0.0F, new float[]{0, 0, 0, 0},
                1.0F, 1.0F, 0.0F, 0.0F, 0.0015F, 0.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 0.0F,
                0.0F, 0.0F, 1.0F
        );

        public boolean requiresPostProcessing() {
            return saturation < 0.995F
                    || Math.abs(brightness - 1.0F) > 0.005F
                    || vignetteStrength > 0.003F
                    || slashProgress > 0.001F
                    || displacementStrength > 0.0002F
                    || distortionStrength > 0.002F
                    || geometryIntensity > 0.003F;
        }
    }

    /** Maps normalized chant seconds (against 3.50s canonical span) to logical CastingState. */
    public static CastingState stateForChantTime(float normalizedChantSeconds) {
        if (normalizedChantSeconds < 0.0F) return CastingState.IDLE;
        if (normalizedChantSeconds < STAGE_1_END) return CastingState.OPENING_BOOK;
        if (normalizedChantSeconds < STAGE_2_END) return CastingState.CHANTING;
        if (normalizedChantSeconds < STAGE_5_END) return CastingState.DISTORTING;
        return CastingState.READY;
    }

    /** Maps post-release elapsed seconds to RELEASING, AFTERMATH, RECOVERY, or IDLE. */
    public static CastingState stateForReleaseTime(float releaseSeconds) {
        if (releaseSeconds < 0.0F) return CastingState.IDLE;
        if (releaseSeconds < PHASE_F_END) return CastingState.RELEASING;
        if (releaseSeconds < PHASE_G_END) return CastingState.AFTERMATH;
        if (releaseSeconds < PHASE_H_END) return CastingState.RECOVERY;
        return CastingState.IDLE;
    }

    /**
     * Evaluates continuous pre-release presentation state across the 3.50-second ritual timeline.
     * Holding past totalChantDuration remains calmly in final poised READY state without looping.
     */
    public static Snapshot evaluateChanting(float chantSeconds, float totalChantDuration, float continuousTime) {
        if (chantSeconds <= 0.0F) {
            return Snapshot.NEUTRAL;
        }
        float duration = totalChantDuration > 0.01F ? totalChantDuration : STAGE_5_END;
        float t = chantSeconds * (STAGE_5_END / duration);
        CastingState state = stateForChantTime(t);
        float chantProgress = clamp01(t / STAGE_5_END);

        // ---- Book HUD lift, open, page turn, and rune glow ----
        float u1 = clamp01(t / STAGE_1_END);
        float bookLift = easeOutCubic(u1);
        float bookOpen = easeInOutCubic(clamp01((t - 0.05F) / (STAGE_1_END - 0.05F)));

        // Smooth page turn during Stage 1 (0.14 - 0.56s) and subtle turn entering instability (2.05 - 2.42s)
        float turn1 = easeInOutQuad(clamp01((t - 0.14F) / 0.42F));
        float turn2 = easeInOutQuad(clamp01((t - 2.05F) / 0.37F));
        float pageTurn = turn1 < 1.0F ? turn1 : (turn2 > 0.0F && turn2 < 1.0F ? turn2 : 0.0F);

        float runeGlow;
        if (t < STAGE_1_END) {
            runeGlow = 0.24F * easeOutQuad(u1);
        } else if (t < STAGE_3_END) {
            runeGlow = lerp(0.24F, 0.72F, easeInOutSine((t - STAGE_1_END) / (STAGE_3_END - STAGE_1_END)));
        } else if (t < STAGE_5_END) {
            runeGlow = lerp(0.72F, 0.96F, easeOutCubic((t - STAGE_3_END) / (STAGE_5_END - STAGE_3_END)));
        } else {
            // Calm, steady breathing glow while held in READY
            runeGlow = 0.95F + 0.04F * (float) Math.sin(continuousTime * 2.4F);
        }
        float bookHoverAmp = easeInOutQuad(clamp01((t - STAGE_3_END) / (STAGE_5_END - STAGE_3_END)));

        // ---- Sequential 4-line trilingual verse fade-in (already-shown lines stay visible!) ----
        float[] lineReveal = new float[4];
        for (int i = 0; i < 4; i++) {
            float uLine = clamp01((t - VERSE_START_SECONDS[i]) / VERSE_FADE_DURATION);
            lineReveal[i] = easeOutCubic(uLine);
        }

        // ---- World dimming, desaturation, vignette, and spatial refraction ----
        float brightness;
        float saturation;
        float vignette;
        float distortion;
        float geometryIntensity;

        if (t < STAGE_1_END) {
            // 0.00 - 0.45s: Entering chant — smooth darkening, edge hairlines & ripples
            float u = easeOutQuad(t / STAGE_1_END);
            brightness = lerp(1.0F, 0.88F, u);
            saturation = lerp(1.0F, 0.84F, u);
            vignette = lerp(0.0F, 0.16F, u);
            distortion = lerp(0.0F, 0.08F, u);
            geometryIntensity = lerp(0.0F, 0.36F, easeOutCubic(u));
        } else if (t < STAGE_2_END) {
            // 0.45 - 1.20s: Arcane construction — geometric rings & spatial arcs unfold cleanly
            float u = easeInOutQuad((t - STAGE_1_END) / (STAGE_2_END - STAGE_1_END));
            brightness = lerp(0.88F, 0.74F, u);
            saturation = lerp(0.84F, 0.54F, u);
            vignette = lerp(0.16F, 0.34F, u);
            distortion = lerp(0.08F, 0.16F, u);
            geometryIntensity = lerp(0.36F, 0.80F, easeOutCubic(u));
        } else if (t < STAGE_3_END) {
            // 1.20 - 2.10s: Spatial lock — rings converge onto cutting plane, deeper dim & refraction
            float u = easeInOutCubic((t - STAGE_2_END) / (STAGE_3_END - STAGE_2_END));
            brightness = lerp(0.74F, 0.56F, u);
            saturation = lerp(0.54F, 0.22F, u);
            vignette = lerp(0.34F, 0.54F, u);
            distortion = lerp(0.16F, 0.35F, u);
            geometryIntensity = lerp(0.80F, 0.94F, u);
        } else if (t < STAGE_4_END) {
            // 2.10 - 3.00s: Spatial instability — slender directional fissure opens, lines tighten into focal pressure
            float u = easeInOutCubic((t - STAGE_3_END) / (STAGE_4_END - STAGE_3_END));
            brightness = lerp(0.56F, 0.44F, u);
            saturation = lerp(0.22F, 0.07F, u);
            vignette = lerp(0.54F, 0.68F, u);
            distortion = lerp(0.35F, 0.52F, u);
            geometryIntensity = lerp(0.94F, 1.00F, u);
        } else if (t < STAGE_5_END) {
            // 3.00 - 3.50s: Final poise — all geometry locks cleanly to plane, hand rises slowly, ambient silences
            float u = easeOutCubic((t - STAGE_4_END) / (STAGE_5_END - STAGE_4_END));
            brightness = lerp(0.44F, 0.40F, u);
            saturation = lerp(0.07F, 0.04F, u);
            vignette = lerp(0.68F, 0.74F, u);
            distortion = lerp(0.52F, 0.58F, u);
            geometryIntensity = 1.00F;
        } else {
            // READY hold (>= 3.50s): calm, stable, ominous poised state without replaying chant
            brightness = 0.40F;
            saturation = 0.04F;
            vignette = 0.74F;
            distortion = 0.58F;
            geometryIntensity = 1.00F;
        }

        // ---- Slender spatial fissure emergence (2.10 - 3.50s) ----
        float slashProgress = 0.0F;
        float slashWidth = 0.00095F;
        float slashGlow = 0.0F;
        if (t >= STAGE_3_END) {
            if (t < STAGE_4_END) {
                float uCrack = clamp01((t - STAGE_3_END) / (STAGE_4_END - STAGE_3_END));
                slashProgress = 0.28F * easeOutCubic(uCrack);
                slashWidth = lerp(0.00055F, 0.00105F, easeOutQuad(uCrack));
                slashGlow = lerp(0.0F, 0.58F, easeOutCubic(uCrack));
            } else if (t < STAGE_5_END) {
                float uPoise = clamp01((t - STAGE_4_END) / (STAGE_5_END - STAGE_4_END));
                slashProgress = lerp(0.28F, 0.36F, easeOutQuart(uPoise));
                slashWidth = lerp(0.00105F, 0.00122F, uPoise);
                slashGlow = lerp(0.58F, 0.78F, easeOutQuad(uPoise));
            } else {
                // Gentle poised shimmer while held past 3.50s
                float breathe = 0.5F + 0.5F * (float) Math.sin((t - STAGE_5_END) * 3.0F);
                slashProgress = 0.36F + 0.008F * breathe;
                slashWidth = 0.00122F + 0.00010F * breathe;
                slashGlow = 0.78F + 0.08F * breathe;
            }
        }

        // ---- Ambient world audio attenuation ----
        // 0.00-0.45: 1.0->0.78 | 0.45-1.20: 0.78->0.42 | 1.20-2.10: 0.42->0.14 | 2.10-3.00: 0.14->0.03 | 3.00-3.50: 0.03->0.00
        float ambientGain;
        if (t < STAGE_1_END) {
            ambientGain = lerp(1.0F, 0.78F, easeInOutQuad(t / STAGE_1_END));
        } else if (t < STAGE_2_END) {
            ambientGain = lerp(0.78F, 0.42F, easeInOutQuad((t - STAGE_1_END) / (STAGE_2_END - STAGE_1_END)));
        } else if (t < STAGE_3_END) {
            ambientGain = lerp(0.42F, 0.14F, easeInOutCubic((t - STAGE_2_END) / (STAGE_3_END - STAGE_2_END)));
        } else if (t < STAGE_4_END) {
            ambientGain = lerp(0.14F, 0.03F, easeOutQuad((t - STAGE_3_END) / (STAGE_4_END - STAGE_3_END)));
        } else if (t < STAGE_5_END) {
            ambientGain = lerp(0.03F, 0.00F, easeOutCubic((t - STAGE_4_END) / (STAGE_5_END - STAGE_4_END)));
        } else {
            ambientGain = 0.0F;
        }

        return new Snapshot(
                state,
                bookLift,
                bookOpen,
                pageTurn,
                runeGlow,
                bookHoverAmp,
                lineReveal,
                saturation,
                brightness,
                vignette,
                slashProgress,
                slashWidth,
                slashGlow,
                0.0F,
                distortion,
                0.0F,
                chantProgress,
                geometryIntensity,
                0.0F, // FOV zoom completely removed in v0.3.0
                0.0F,
                ambientGain
        );
    }

    /**
     * Evaluates continuous post-release choreography (0.00 - 2.20s).
     */
    public static Snapshot evaluateRelease(float releaseSeconds, float flashScale) {
        if (releaseSeconds >= PHASE_H_END) {
            return Snapshot.NEUTRAL;
        }
        float t = Math.max(0.0F, releaseSeconds);
        CastingState state = stateForReleaseTime(t);
        float[] fullLines = new float[]{1, 1, 1, 1};

        // Book stays briefly open during impact, then closes smoothly in Recovery
        float closeU = easeInOutCubic(clamp01((t - PHASE_G_END) / 1.05F));
        float bookOpen = 1.0F - closeU;
        float bookLift = 1.0F - easeInOutQuad(clamp01((t - 0.80F) / 1.05F));
        float runeGlow = 1.0F - easeOutQuad(clamp01(t / 0.72F));

        // Geometric structure snaps inward & vanishes immediately upon release (0.00 - 0.09s)
        float geometryIntensity = 1.0F - easeOutQuart(clamp01(t / 0.09F));

        float saturation;
        float brightness;
        float vignette;
        float slashProgress;
        float slashWidth;
        float slashGlow;
        float displacement;
        float distortion;
        float impactProgress;
        float cameraImpulse;
        float ambientGain;

        if (t < PHASE_F_END) {
            // Release Instant (0.00 - 0.14s): razor rift pierces edge-to-edge + crisp spatial fault displacement
            float uF = clamp01(t / PHASE_F_END);
            slashProgress = lerp(0.36F, 1.24F, easeOutExpo(clamp01(t / 0.042F)));
            slashWidth = lerp(0.0014F, 0.0044F, easeOutCubic(clamp01(t / 0.048F)));
            slashGlow = lerp(0.80F, 1.45F, easeOutCubic(uF));

            // Peak directional spatial fault offset ~2.6% of screen short side
            displacement = 0.026F * easeOutQuart(clamp01(t / 0.042F));
            distortion = lerp(0.58F, 0.96F, easeOutQuad(uF));
            impactProgress = 0.0F;

            // Brief, strictly bounded contrast flash (never prolonged whiteout)
            float flashPulse = (float) Math.exp(-Math.pow((t - 0.022F) / 0.020F, 2.0));
            brightness = 0.48F + flashPulse * 0.68F * clamp01(flashScale);
            saturation = 0.02F;
            vignette = 0.70F;
            cameraImpulse = 0.0F;
            ambientGain = 0.0F;
        } else if (t < PHASE_G_END) {
            // Impact & Aftermath (0.14 - 0.65s): elastic fault snap-back + silver ray dissolution
            float uG = clamp01((t - PHASE_F_END) / (PHASE_G_END - PHASE_F_END));
            slashProgress = 1.24F;
            slashWidth = lerp(0.0042F, 0.0010F, easeOutCubic(uG));
            slashGlow = lerp(1.38F, 0.14F, easeInOutQuad(uG));

            displacement = 0.026F * (1.0F - easeOutCubic(uG));
            distortion = lerp(0.88F, 0.16F, easeOutCubic(uG));
            impactProgress = easeInOutQuad(uG);

            saturation = lerp(0.04F, 0.28F, easeInQuad(uG));
            brightness = lerp(0.58F, 0.78F, easeOutQuad(uG));
            vignette = lerp(0.66F, 0.42F, easeOutQuad(uG));

            float dtPunch = t - PHASE_F_END;
            cameraImpulse = (float) Math.exp(-dtPunch * 12.0F) * (float) Math.sin(dtPunch * 42.0F + 0.45F);
            ambientGain = lerp(0.0F, 0.22F, easeInQuad(uG));
        } else {
            // Recovery (0.65 - 2.20s): smooth restoration of color, brightness, and ambient sound
            float uH = clamp01((t - PHASE_G_END) / (PHASE_H_END - PHASE_G_END));
            float smooth = easeInOutCubic(uH);

            slashProgress = uH < 0.20F ? 1.24F : 0.0F;
            slashWidth = 0.0008F * (1.0F - clamp01(uH / 0.20F));
            slashGlow = 0.14F * (1.0F - easeOutQuad(clamp01(uH / 0.22F)));
            displacement = 0.0F;
            distortion = 0.16F * (1.0F - easeOutCubic(clamp01(uH / 0.45F)));
            impactProgress = 1.0F;

            saturation = lerp(0.28F, 1.0F, smooth);
            brightness = lerp(0.78F, 1.0F, smooth);
            vignette = lerp(0.42F, 0.0F, easeOutCubic(uH));
            cameraImpulse = 0.0F;
            ambientGain = lerp(0.22F, 1.0F, easeInOutQuad(uH));
        }

        return new Snapshot(
                state,
                bookLift,
                bookOpen,
                0.0F,
                runeGlow,
                0.0F,
                fullLines,
                saturation,
                brightness,
                vignette,
                slashProgress,
                slashWidth,
                slashGlow,
                displacement,
                distortion,
                impactProgress,
                1.0F,
                geometryIntensity,
                0.0F, // FOV zoom completely removed in v0.3.0
                cameraImpulse,
                ambientGain
        );
    }

    /** Smoothly interpolates from an interrupted chant back to NEUTRAL on cancel. */
    public static Snapshot evaluateCancelRecovery(Snapshot from, float cancelElapsedSeconds) {
        if (from == null || cancelElapsedSeconds >= CANCEL_RECOVERY_DURATION) {
            return Snapshot.NEUTRAL;
        }
        float u = easeOutCubic(clamp01(cancelElapsedSeconds / CANCEL_RECOVERY_DURATION));
        float[] lines = new float[4];
        for (int i = 0; i < 4; i++) {
            lines[i] = lerp(from.lineReveal()[i], 0.0F, u);
        }
        return new Snapshot(
                CastingState.CANCELLED,
                lerp(from.bookLift(), 0.0F, u),
                lerp(from.bookOpen(), 0.0F, u),
                0.0F,
                lerp(from.runeGlow(), 0.0F, u),
                0.0F,
                lines,
                lerp(from.saturation(), 1.0F, u),
                lerp(from.brightness(), 1.0F, u),
                lerp(from.vignetteStrength(), 0.0F, u),
                lerp(from.slashProgress(), 0.0F, u),
                lerp(from.slashWidth(), 0.0F, u),
                lerp(from.slashGlow(), 0.0F, u),
                0.0F,
                lerp(from.distortionStrength(), 0.0F, u),
                0.0F,
                lerp(from.chantProgress(), 0.0F, u),
                lerp(from.geometryIntensity(), 0.0F, u),
                0.0F,
                0.0F,
                lerp(from.ambientAudioGain(), 1.0F, u)
        );
    }

    // ---- Nonlinear Easing Functions ----

    public static float clamp01(float v) { return Math.max(0.0F, Math.min(1.0F, v)); }
    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    public static float easeInQuad(float t) { return t * t; }
    public static float easeOutQuad(float t) { return 1.0F - (1.0F - t) * (1.0F - t); }
    public static float easeInOutQuad(float t) { return t < 0.5F ? 2.0F * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 2.0) * 0.5F; }
    public static float easeInCubic(float t) { return t * t * t; }
    public static float easeOutCubic(float t) { float inv = 1.0F - t; return 1.0F - inv * inv * inv; }
    public static float easeInOutCubic(float t) { return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0) * 0.5F; }
    public static float easeOutQuart(float t) { float inv = 1.0F - t; return 1.0F - inv * inv * inv * inv; }
    public static float easeOutExpo(float t) { return t >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -10.0 * t); }
    public static float easeInOutSine(float t) { return -0.5F * ((float) Math.cos(Math.PI * t) - 1.0F); }
}
