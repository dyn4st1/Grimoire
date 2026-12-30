package com.grimoire.casting;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TomeTimingTest {
    @Test
    void versesRevealMonotonicallyAcrossThreePointFiveSecondsAndStayVisible() {
        float[] previous = new float[4];
        int[] firstTick = new int[4];
        for (int tick = 1; tick <= 90; tick++) {
            var snap = SpellTimeline.evaluateChanting(tick / 20.0F, 3.5F, tick / 20.0F);
            assertEquals(0.0F, snap.fovModifierOffset(), 1e-6F, "No FOV zoom allowed during chant");
            for (int line = 0; line < 4; line++) {
                float v = snap.lineReveal()[line];
                assertTrue(v >= previous[line] - 1e-6F && v <= 1.0F);
                if (v > 0.0F && firstTick[line] == 0) {
                    firstTick[line] = tick;
                }
            }
            previous = snap.lineReveal();
        }
        assertArrayEquals(new float[]{1, 1, 1, 1}, previous, 1e-4F);
        // Verses appear sequentially in stages 1..4
        for (int i = 1; i < 4; i++) {
            assertTrue(firstTick[i] - firstTick[i - 1] >= 12,
                    "Verse " + (i + 1) + " should appear distinctly after verse " + i);
        }
    }

    @Test
    void seventyTickWindowOnlyReleasesOnce() {
        var s = new CastingSession(17, java.util.UUID.randomUUID(), null,
                net.minecraft.world.InteractionHand.MAIN_HAND, 0, 1000, 70, 200,
                com.grimoire.spell.SeveranceAngle.DEFAULT);
        assertFalse(s.isReady(1069));
        s.updateState(1070);
        assertTrue(s.isReady(1070));
        assertTrue(s.tryMarkReleased());
        assertFalse(s.tryMarkReleased());
    }
}
