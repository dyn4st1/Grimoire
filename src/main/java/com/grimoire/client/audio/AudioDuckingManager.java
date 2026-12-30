package com.grimoire.client.audio;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Non-destructive temporary audio gain attenuation controller.
 *
 * Rules strictly upheld:
 * - NEVER modifies persistent Minecraft volume options (mc.options / options.txt).
 * - NEVER sets system master volume or SoundSource.MASTER to zero.
 * - Only attenuates world/ambient sound categories via transient SoundManager#updateSourceVolume
 *   and live volume-multiplying wrappers for newly triggered non-Grimoire sounds.
 * - Immediately restores every category to the player's exact original user option on recovery,
 *   cancellation, death, pause, disconnect, or resource reload.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AudioDuckingManager {
    private static final SoundSource[] DUCKED_CATEGORIES = new SoundSource[]{
            SoundSource.MUSIC,
            SoundSource.RECORDS,
            SoundSource.WEATHER,
            SoundSource.BLOCKS,
            SoundSource.HOSTILE,
            SoundSource.NEUTRAL,
            SoundSource.PLAYERS,
            SoundSource.AMBIENT
    };

    private static float currentGain = 1.0F;
    private static float lastAppliedGain = 1.0F;
    private static boolean duckingActive = false;

    private AudioDuckingManager() {}

    public static float getCurrentGain() {
        return duckingActive ? currentGain : 1.0F;
    }

    public static boolean isDuckingActive() {
        return duckingActive;
    }

    /**
     * Smoothly updates live ambient category gain (0.0 = temporary silence, 1.0 = full user volume).
     */
    public static void setTargetGain(float targetGain) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || mc.getSoundManager() == null) {
            return;
        }

        if (!ClientConfig.enableAudioDucking()) {
            if (duckingActive) {
                restoreImmediately();
            }
            return;
        }

        float clamped = Math.max(0.0F, Math.min(1.0F, targetGain));
        if (clamped >= 0.996F) {
            if (duckingActive) {
                restoreImmediately();
            }
            return;
        }

        duckingActive = true;
        currentGain = clamped;

        // Throttle OpenAL channel updates to meaningful delta changes to avoid spamming sound threads
        if (Math.abs(currentGain - lastAppliedGain) >= 0.012F || (currentGain == 0.0F && lastAppliedGain != 0.0F)) {
            applyTransientCategoryVolumes(mc, currentGain);
            lastAppliedGain = currentGain;
        }
    }

    /**
     * Unconditionally restores every attenuated SoundSource back to the user's unmodified option values.
     */
    public static void restoreImmediately() {
        currentGain = 1.0F;
        lastAppliedGain = 1.0F;
        boolean wasActive = duckingActive;
        duckingActive = false;

        Minecraft mc = Minecraft.getInstance();
        if (wasActive && mc.options != null && mc.getSoundManager() != null) {
            applyTransientCategoryVolumes(mc, 1.0F);
        }
    }

    private static void applyTransientCategoryVolumes(Minecraft mc, float multiplier) {
        SoundManager manager = mc.getSoundManager();
        for (SoundSource category : DUCKED_CATEGORIES) {
            float userVolume = mc.options.getSoundSourceVolume(category);
            // Only alters live OpenAL source gain; NEVER writes to mc.options
            manager.updateSourceVolume(category, userVolume * multiplier);
        }
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        if (!duckingActive || currentGain >= 0.996F) {
            return;
        }
        SoundInstance original = event.getSound();
        if (original == null) {
            return;
        }

        // Never attenuate Project Grimoire's own spell audio or UI/Master/Voice channels
        ResourceLocation loc = original.getLocation();
        if (loc != null && GrimoireMod.MOD_ID.equals(loc.getNamespace())) {
            return;
        }
        SoundSource source = original.getSource();
        if (source == SoundSource.MASTER || source == SoundSource.VOICE) {
            return;
        }

        // Prevent double-wrapping
        if (original instanceof DuckedSoundInstance) {
            return;
        }

        // If world is near-silent, still wrap dynamically so volume recovers if sound continues into recovery
        event.setSound(new DuckedSoundInstance(original));
    }

    /**
     * Lightweight delegating SoundInstance that multiplies volume by the live ducking multiplier.
     */
    private static final class DuckedSoundInstance implements SoundInstance {
        private final SoundInstance delegate;

        private DuckedSoundInstance(SoundInstance delegate) {
            this.delegate = delegate;
        }

        @Override
        public @NotNull ResourceLocation getLocation() {
            return delegate.getLocation();
        }

        @Override
        public @Nullable WeighedSoundEvents resolve(@NotNull SoundManager manager) {
            return delegate.resolve(manager);
        }

        @Override
        public @NotNull Sound getSound() {
            return delegate.getSound();
        }

        @Override
        public @NotNull SoundSource getSource() {
            return delegate.getSource();
        }

        @Override
        public boolean isLooping() {
            return delegate.isLooping();
        }

        @Override
        public boolean isRelative() {
            return delegate.isRelative();
        }

        @Override
        public int getDelay() {
            return delegate.getDelay();
        }

        @Override
        public float getVolume() {
            return delegate.getVolume() * AudioDuckingManager.getCurrentGain();
        }

        @Override
        public float getPitch() {
            return delegate.getPitch();
        }

        @Override
        public double getX() {
            return delegate.getX();
        }

        @Override
        public double getY() {
            return delegate.getY();
        }

        @Override
        public double getZ() {
            return delegate.getZ();
        }

        @Override
        public @NotNull Attenuation getAttenuation() {
            return delegate.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public boolean canPlaySound() {
            return delegate.canPlaySound();
        }
    }
}
