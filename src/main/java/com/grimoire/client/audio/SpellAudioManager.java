package com.grimoire.client.audio;

import com.grimoire.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Coordinates all 10 procedural audio cues synchronized with the v0.3.0 3.50-second ritual timeline:
 * - 0.00-0.45s (Enter):       book_open (0.00s), incantation (0.08s), page_turn (0.16s)
 * - 0.45-1.20s (Construct):   looping spatial_hum begins swelling smoothly (0.45s)
 * - 1.20-2.10s (Lock):        tension_rise (1.22s), deep heartbeat #1 (1.65s), hum builds
 * - 2.10-3.00s (Instability): secondary page_turn (2.08s), deep heartbeat #2 (2.48s)
 * - 3.00-3.50s (Final Poise): spatial_hum tapers into eerie near-complete silence (3.08-3.42s)
 * - Release:                  Layer 1 dimensional_cut (0.00s), Layer 2 spatial_rupture (0.09s),
 *                             book_close (0.70s), Layer 3 distant_collapse (0.82s)
 */
public final class SpellAudioManager {
    private boolean playedBookOpen;
    private boolean playedPageTurn1;
    private boolean playedPageTurn2;
    private boolean playedIncantation;
    private boolean playedTensionRise;
    private boolean playedHeartbeat1;
    private boolean playedHeartbeat2;

    private boolean playedCutLayer1;
    private boolean playedRuptureLayer2;
    private boolean playedBookClose;
    private boolean playedCollapseLayer3;

    private SpatialHumLoopSound activeHumSound;
    private SoundInstance activeIncantationSound;

    public void onChantStart() {
        stopChantLoops();
        resetPreReleaseFlags();
        resetPostReleaseFlags();

        playSpellCue(ModSounds.BOOK_OPEN.get(), 0.90F, 1.0F);
        playedBookOpen = true;
    }

    /**
     * Evaluates continuous pre-release cues along the v0.3.0 0.00-3.50s+ timeline.
     */
    public void updateChant(float canonicalSeconds) {
        if (!playedBookOpen && canonicalSeconds >= 0.0F) {
            playSpellCue(ModSounds.BOOK_OPEN.get(), 0.90F, 1.0F);
            playedBookOpen = true;
        }
        if (!playedIncantation && canonicalSeconds >= 0.08F) {
            if (com.grimoire.config.ClientConfig.enableChantVoice()) {
                SpellVoiceManager.playForSpell(com.grimoire.spell.WorldSeveranceSpell.ID);
            } else {
                activeIncantationSound = createMasterSpellSound(ModSounds.INCANTATION.get(), 0.72F, 1.08F);
                Minecraft.getInstance().getSoundManager().play(activeIncantationSound);
            }
            playedIncantation = true;
        }
        if (!playedPageTurn1 && canonicalSeconds >= 0.16F) {
            playSpellCue(ModSounds.PAGE_TURN.get(), 0.82F, 1.02F);
            playedPageTurn1 = true;
        }
        if (canonicalSeconds >= 0.45F && activeHumSound == null) {
            activeHumSound = new SpatialHumLoopSound();
            Minecraft.getInstance().getSoundManager().play(activeHumSound);
        }
        if (activeHumSound != null) {
            float humVol;
            if (canonicalSeconds < 1.20F) {
                humVol = 0.08F + 0.28F * Math.min(1.0F, (canonicalSeconds - 0.45F) / 0.75F);
            } else if (canonicalSeconds < 2.10F) {
                humVol = 0.36F + 0.30F * Math.min(1.0F, (canonicalSeconds - 1.20F) / 0.90F);
            } else if (canonicalSeconds < 3.05F) {
                humVol = 0.66F + 0.10F * Math.min(1.0F, (canonicalSeconds - 2.10F) / 0.95F);
            } else {
                // Hush smoothly into eerie near-silence during final poise (3.05-3.45s)
                humVol = 0.76F * Math.max(0.03F, (3.45F - canonicalSeconds) / 0.40F);
            }
            activeHumSound.setTargetVolume(humVol);
        }
        if (!playedTensionRise && canonicalSeconds >= 1.22F) {
            playSpellCue(ModSounds.TENSION_RISE.get(), 0.74F, 1.04F);
            playedTensionRise = true;
        }
        if (!playedHeartbeat1 && canonicalSeconds >= 1.65F) {
            playSpellCue(ModSounds.HEARTBEAT.get(), 0.78F, 0.96F);
            playedHeartbeat1 = true;
        }
        if (!playedPageTurn2 && canonicalSeconds >= 2.08F) {
            playSpellCue(ModSounds.PAGE_TURN.get(), 0.56F, 1.06F);
            playedPageTurn2 = true;
        }
        if (!playedHeartbeat2 && canonicalSeconds >= 2.48F) {
            playSpellCue(ModSounds.HEARTBEAT.get(), 0.92F, 0.91F);
            playedHeartbeat2 = true;
        }
    }

    public void onReleaseStart() {
        stopChantLoops();
        resetPostReleaseFlags();

        // Layer 1 (0.00s): razor-sharp high-frequency spatial tear
        playSpellCue(ModSounds.DIMENSIONAL_CUT.get(), 1.0F, 1.0F);
        playedCutLayer1 = true;
    }

    public void updateRelease(float releaseSeconds) {
        if (!playedCutLayer1) {
            playSpellCue(ModSounds.DIMENSIONAL_CUT.get(), 1.0F, 1.0F);
            playedCutLayer1 = true;
        }
        if (!playedRuptureLayer2 && releaseSeconds >= 0.09F) {
            playSpellCue(ModSounds.SPATIAL_RUPTURE.get(), 1.0F, 0.96F);
            playedRuptureLayer2 = true;
        }
        if (!playedBookClose && releaseSeconds >= 0.70F) {
            playSpellCue(ModSounds.BOOK_CLOSE.get(), 0.76F, 1.0F);
            playedBookClose = true;
        }
        if (!playedCollapseLayer3 && releaseSeconds >= 0.82F) {
            playSpellCue(ModSounds.DISTANT_COLLAPSE.get(), 0.90F, 0.94F);
            playedCollapseLayer3 = true;
        }
    }

    public void onCancel(boolean playCloseCue) {
        stopChantLoops();
        resetPreReleaseFlags();
        resetPostReleaseFlags();
        if (playCloseCue) {
            playSpellCue(ModSounds.BOOK_CLOSE.get(), 0.68F, 1.02F);
        }
    }

    public void resetAll() {
        stopChantLoops();
        resetPreReleaseFlags();
        resetPostReleaseFlags();
    }

    private void stopChantLoops() {
        Minecraft mc = Minecraft.getInstance();
        if (activeHumSound != null) {
            activeHumSound.stopLoop();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().stop(activeHumSound);
            }
            activeHumSound = null;
        }
        if (activeIncantationSound != null) {
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().stop(activeIncantationSound);
            }
            activeIncantationSound = null;
        }
        SpellVoiceManager.stopCurrent();
    }

    private void resetPreReleaseFlags() {
        playedBookOpen = false;
        playedPageTurn1 = false;
        playedPageTurn2 = false;
        playedIncantation = false;
        playedTensionRise = false;
        playedHeartbeat1 = false;
        playedHeartbeat2 = false;
    }

    private void resetPostReleaseFlags() {
        playedCutLayer1 = false;
        playedRuptureLayer2 = false;
        playedBookClose = false;
        playedCollapseLayer3 = false;
    }

    private static void playSpellCue(SoundEvent soundEvent, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) return;
        mc.getSoundManager().play(createMasterSpellSound(soundEvent, volume, pitch));
    }

    private static SoundInstance createMasterSpellSound(SoundEvent soundEvent, float volume, float pitch) {
        return new SimpleSoundInstance(
                soundEvent.getLocation(),
                SoundSource.MASTER,
                volume,
                pitch,
                RandomSource.create(),
                false,
                0,
                SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0,
                true
        );
    }

    private static final class SpatialHumLoopSound extends AbstractTickableSoundInstance {
        private float targetVolume = 0.08F;

        SpatialHumLoopSound() {
            super(ModSounds.SPATIAL_HUM.get(), SoundSource.MASTER, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.05F;
            this.pitch = 1.0F;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        void setTargetVolume(float vol) {
            this.targetVolume = Math.max(0.01F, Math.min(1.0F, vol));
        }

        void stopLoop() {
            this.stop();
        }

        @Override
        public void tick() {
            this.volume += (this.targetVolume - this.volume) * 0.25F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
