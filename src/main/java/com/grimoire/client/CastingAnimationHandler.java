package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.CastingState;
import com.grimoire.casting.SpellTimeline;
import com.grimoire.spell.FlashStepSpell;
import com.grimoire.spell.RiftSlashSpell;
import com.grimoire.spell.StoneAegisSpell;
import com.grimoire.spell.WindGustSpell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Single-arm first-person ritual gesture handler (v0.4.1):
 * - World Severance: preserves V0.3.0's exact 3.00-3.50s slow rise & slash sweep
 * - Instant spells (Wind Gust, Flash Step, Stone Aegis): distinct snappy palm/guard gestures
 * - Basic chanted spells (Rift Slash, Vital Breath, Frost Ring, Ember Sigil, Thunder Lance):
 *   clean late-chant hand poise & crisp release sweep
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CastingAnimationHandler {
    private static final float HAND_RISE_START_PROGRESS = SpellTimeline.STAGE_4_END / SpellTimeline.STAGE_5_END;
    private static GrimoireRenderer sharedRenderer;

    private CastingAnimationHandler() {}

    static GrimoireRenderer getOrCreateRenderer() {
        if (sharedRenderer == null) {
            sharedRenderer = new GrimoireRenderer();
        }
        return sharedRenderer;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null) return;

        // 1. Instant spell crisp gestures (Wind Gust thrust / Flash Step flick / Stone Aegis brace)
        float instSec = ClientCastingManager.getInstantGestureElapsed();
        if (instSec < 0.34F && !ClientCastingManager.isWorldSeveranceActive() && !ClientCastingManager.isCastingBasicChant()) {
            renderInstantSpellHand(event, mc, player, instSec, ClientCastingManager.getInstantGestureSpellId());
            return;
        }

        // 2. Basic chanted spell gesture (Rift Slash, Vital Breath, Frost Ring, Ember Sigil, Thunder Lance)
        boolean basicChanting = ClientCastingManager.isCastingBasicChant();
        float basicRelSec = ClientCastingManager.getBasicReleaseElapsed();
        if ((basicChanting || basicRelSec < 0.42F) && !ClientCastingManager.isWorldSeveranceActive()) {
            renderBasicChantHand(event, mc, player, basicChanting, basicRelSec);
            return;
        }

        // 3. Preserved V0.3.0 World Severance ritual hand animation
        SpellTimeline.Snapshot snap = ClientCastingManager.getCurrentSnapshot();
        CastingState state = snap.state();
        boolean preparing = state.isActivelyChanting();
        boolean strike = state.isPostReleasePresentation();
        boolean cancelling = state == CastingState.CANCELLED;
        if (!preparing && !strike && !cancelling) return;

        float seconds = ClientCastingManager.elapsed();
        float hide = preparing
                ? smooth(seconds / 0.22F)
                : strike
                ? 1.0F - smooth((seconds - 0.52F) / 0.26F)
                : 1.0F - smooth(seconds / 0.30F);
        if (hide <= 0.0F) return;

        PoseStack pose = event.getPoseStack();
        if (hide < 0.999F) {
            pose.translate(0.0F, -hide * 0.92F, 0.0F);
            return;
        }
        event.setCanceled(true);

        if (event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible()) return;

        float rise;
        if (preparing) {
            float prog = ClientCastingManager.progress();
            rise = smooth((prog - HAND_RISE_START_PROGRESS) / (1.0F - HAND_RISE_START_PROGRESS));
        } else if (strike) {
            rise = 1.0F - smooth((seconds - 0.14F) / 0.36F);
        } else {
            rise = snap.bookLift() * (1.0F - smooth(seconds / 0.25F));
            if (snap.chantProgress() < HAND_RISE_START_PROGRESS) rise = 0.0F;
        }
        if (rise < 0.001F) return;

        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;

        float k = strike ? SpellTimeline.easeOutCubic(SpellTimeline.clamp01(seconds / 0.16F)) : 0.0F;
        float sign = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float theta = ClientCastingManager.getActiveVisualAngle().getRadiansF();
        float dx = Mth.cos(theta);
        float dy = Mth.sin(theta);
        float arc = (float) Math.sin(k * Math.PI);
        float breathe = 0.006F * Mth.sin(ClientCastingManager.getContinuousTimeSeconds() * 2.4F);

        float x = sign * (0.39F - 0.10F * rise - 0.09F * arc) + (0.105F - 0.23F * k) * dx * sign;
        float y = -0.76F + 0.62F * rise + (0.10F - 0.25F * k) * dy * sign + breathe * rise;

        renderSkinArm(pose, event, renderer, player, sign, x, y, -0.68F - 0.14F * arc,
                sign * (25.0F + 16.0F * arc - 6.0F * k), -28.0F - 14.0F * arc, 14.0F * sign);
    }

    private static void renderInstantSpellHand(RenderHandEvent event, Minecraft mc, AbstractClientPlayer player,
                                               float sec, ResourceLocation spellId) {
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible()) return;
        event.setCanceled(true);
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;

        float sign = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float thrust = sec < 0.11F
                ? SpellTimeline.easeOutCubic(sec / 0.11F)
                : 1.0F - smooth((sec - 0.11F) / 0.23F);

        if (StoneAegisSpell.ID.equals(spellId)) {
            // Solid defensive vertical ward raise across chest
            renderSkinArm(event.getPoseStack(), event, renderer, player, sign,
                    sign * (0.34F - 0.22F * thrust), -0.64F + 0.44F * thrust, -0.66F - 0.10F * thrust,
                    sign * (42.0F * thrust), -20.0F, 28.0F * sign);
        } else if (FlashStepSpell.ID.equals(spellId)) {
            // Swift spatial snap pull-back
            renderSkinArm(event.getPoseStack(), event, renderer, player, sign,
                    sign * (0.42F - 0.14F * thrust), -0.62F + 0.28F * thrust, -0.58F - 0.26F * thrust,
                    sign * (8.0F - 18.0F * thrust), -38.0F, 6.0F * sign);
        } else {
            // Wind Gust crisp forward palm thrust
            renderSkinArm(event.getPoseStack(), event, renderer, player, sign,
                    sign * (0.40F - 0.16F * thrust), -0.58F + 0.36F * thrust, -0.62F - 0.34F * thrust,
                    sign * (18.0F - 12.0F * thrust), -48.0F - 18.0F * thrust, 10.0F * sign);
        }
    }

    private static void renderBasicChantHand(RenderHandEvent event, Minecraft mc, AbstractClientPlayer player,
                                             boolean chanting, float releaseSec) {
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible()) return;
        float rise;
        float k = 0.0F;
        if (chanting) {
            float prog = ClientCastingManager.progress();
            if (prog < 0.55F) return;
            rise = smooth((prog - 0.55F) / 0.45F);
        } else {
            k = SpellTimeline.easeOutCubic(SpellTimeline.clamp01(releaseSec / 0.14F));
            rise = 1.0F - smooth((releaseSec - 0.16F) / 0.26F);
        }
        if (rise < 0.005F) return;

        event.setCanceled(true);
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;

        float sign = player.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        ResourceLocation sid = chanting ? ClientCastingManager.getActiveSpellId() : ClientCastingManager.getBasicReleaseSpellId();
        boolean isSlash = RiftSlashSpell.ID.equals(sid);
        float theta = isSlash ? ClientCastingManager.getActiveVisualAngle().getRadiansF() : 0.0F;
        float dx = isSlash ? Mth.cos(theta) : 0.0F;
        float dy = isSlash ? Mth.sin(theta) : 1.0F;
        float arc = (float) Math.sin(k * Math.PI);

        float x = sign * (0.40F - 0.09F * rise - 0.08F * arc) + (0.09F - 0.22F * k) * dx * sign;
        float y = -0.72F + 0.54F * rise + (isSlash ? (0.09F - 0.22F * k) * dy * sign : 0.08F * arc);
        renderSkinArm(event.getPoseStack(), event, renderer, player, sign, x, y, -0.66F - 0.16F * arc,
                sign * (22.0F + 14.0F * arc - 8.0F * k), -30.0F - 14.0F * arc, 12.0F * sign);
    }

    private static void renderSkinArm(
            PoseStack pose, RenderHandEvent event, PlayerRenderer renderer,
            AbstractClientPlayer player, float sign,
            float x, float y, float z, float rotZ, float rotX, float rotY
    ) {
        pose.pushPose();
        try {
            pose.translate(x, y, z);
            pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
            pose.mulPose(Axis.XP.rotationDegrees(rotX));
            pose.mulPose(Axis.YP.rotationDegrees(rotY));
            pose.scale(0.69F, 0.69F, 0.69F);
            pose.translate(sign * 0.375F, -0.75F, 0.0F);
            if (sign > 0) {
                renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            } else {
                renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
        } finally {
            pose.popPose();
        }
    }

    private static float smooth(float u) {
        u = SpellTimeline.clamp01(u);
        return u * u * (3.0F - 2.0F * u);
    }
}
