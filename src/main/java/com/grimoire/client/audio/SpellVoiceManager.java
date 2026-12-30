package com.grimoire.client.audio;

import com.grimoire.config.ClientConfig;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.EmberSigilSpell;
import com.grimoire.spell.FrostRingSpell;
import com.grimoire.spell.RiftSlashSpell;
import com.grimoire.spell.ThunderLanceSpell;
import com.grimoire.spell.VitalBreathSpell;
import com.grimoire.spell.WorldSeveranceSpell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * Single-channel Japanese chanting voiceover manager (v0.5.0 Stage E).
 *
 * Guarantees:
 * - Never overlaps two chant voiceovers or loops infinitely.
 * - Strictly respects independent `enableChantVoice` toggle and `chantVoiceVolume` control.
 * - Stops immediately upon chant cancel, Flash Step interrupt, death, dimension change,
 *   disconnect, pause, or Casting Mode exit.
 */
public final class SpellVoiceManager {
    private static SoundInstance activeVoice = null;

    private SpellVoiceManager() {}

    public static void playForSpell(@Nullable ResourceLocation spellId) {
        stopCurrent();
        if (spellId == null || !ClientConfig.enableChantVoice()) return;
        float vol = ClientConfig.chantVoiceVolume();
        if (vol <= 0.01F) return;

        SoundEvent event = resolveVoiceSound(spellId);
        if (event == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() == null) return;

        SoundInstance inst = new SimpleSoundInstance(
                event.getLocation(),
                SoundSource.MASTER,
                vol,
                1.0F,
                RandomSource.create(),
                false,
                0,
                SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0,
                true
        );
        activeVoice = inst;
        mc.getSoundManager().play(inst);
    }

    public static void stopCurrent() {
        if (activeVoice != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().stop(activeVoice);
            }
            activeVoice = null;
        }
    }

    @Nullable
    public static SoundEvent resolveVoiceSound(ResourceLocation spellId) {
        if (RiftSlashSpell.ID.equals(spellId)) return ModSounds.VOICE_RIFT_SLASH.get();
        if (VitalBreathSpell.ID.equals(spellId)) return ModSounds.VOICE_VITAL_BREATH.get();
        if (FrostRingSpell.ID.equals(spellId)) return ModSounds.VOICE_FROST_RING.get();
        if (EmberSigilSpell.ID.equals(spellId)) return ModSounds.VOICE_EMBER_SIGIL.get();
        if (ThunderLanceSpell.ID.equals(spellId)) return ModSounds.VOICE_THUNDER_LANCE.get();
        if (HunterProfile.RIFT_FAULT_ID.equals(spellId)) return ModSounds.VOICE_RIFT_FAULT.get();
        if (HunterProfile.GRAVITY_ANCHOR_ID.equals(spellId)) return ModSounds.VOICE_GRAVITY_ANCHOR.get();
        if (HunterProfile.CRYSTAL_BASTION_ID.equals(spellId)) return ModSounds.VOICE_CRYSTAL_BASTION.get();
        if (WorldSeveranceSpell.ID.equals(spellId)) return ModSounds.VOICE_WORLD_SEVERANCE.get();
        return null;
    }
}
