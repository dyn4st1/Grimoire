package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.SpellTimeline;
import com.grimoire.config.ClientConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Restrained release-only camera feedback (v0.3.0).
 *
 * Per v0.3.0 design:
 * - Chanting FOV zoom and camera pull-in are COMPLETELY REMOVED (zero ComputeFovModifierEvent alteration).
 * - Preserves only a brief, crisp, directional impact recoil at the moment of release aftermath,
 *   scaled cleanly by ClientConfig.cameraShakeIntensity().
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CameraEffectHandler {
    private CameraEffectHandler() {}

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float shakeScale = ClientConfig.cameraShakeIntensity();
        if (shakeScale <= 0.001F) {
            return;
        }

        SpellTimeline.Snapshot snap = ClientCastingManager.getCurrentSnapshot();
        float impulse = snap.cameraImpulse();
        if (Math.abs(impulse) <= 0.0005F) {
            return;
        }

        // Crisp, directional, strictly bounded camera recoil aligned with the slash plane (max ~1.4 deg)
        float theta = ClientCastingManager.getActiveVisualAngle().getRadiansF();
        float rollKick = impulse * 1.35F * shakeScale * (float) Math.cos(theta - Math.PI * 0.25);
        float pitchKick = impulse * 0.85F * shakeScale;
        float yawKick = impulse * 0.50F * shakeScale * (float) Math.sin(theta);

        event.setRoll(event.getRoll() + rollKick);
        event.setPitch(event.getPitch() + pitchKick);
        event.setYaw(event.getYaw() + yawKick);
    }
}
