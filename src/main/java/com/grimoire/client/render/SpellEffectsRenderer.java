package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ClientConfig;
import com.grimoire.network.CastingPackets;
import com.grimoire.spell.SeveranceAngle;
import com.grimoire.world.SeveranceGeometry;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Original 3D world-space geometric spell renderer for all 8 basic spells (v0.4.1):
 * 1. Wind Gust (引风): translucent air-pressure rings & aerodynamic flow streamlines
 * 2. Rift Slash (裂空): sharp compact 12m silver-violet spatial crescent blade
 * 3. Flash Step (闪步): twin hexagonal phase rings + crisp spatial dash streak
 * 4. Vital Breath (生息): emerald-gold rising geometric lotus & hex light rings
 * 5. Stone Aegis (岩障): orbiting faceted basalt-amber shield plates & ward bands
 * 6. Frost Ring (霜环): expanding crystalline hexagonal ice-shard crown & floor lattice
 * 7. Ember Sigil (烬印): persistent crimson-gold circular rune array & ember light pillars
 * 8. Thunder Lance (雷矢): jagged bright linear lightning spear & forked arcs stopping at walls
 *
 * Depth-tested geometry rendered at AFTER_TRANSLUCENT_BLOCKS for Oculus ON & OFF compatibility.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpellEffectsRenderer {
    private static final int MAX_ACTIVE = 36;
    private static final List<ActiveEffect> EFFECTS = new ArrayList<>();

    private SpellEffectsRenderer() {}

    public static void spawnFromPacket(CastingPackets.S2CSpellEffectPacket p) {
        if (EFFECTS.size() >= MAX_ACTIVE) EFFECTS.remove(0);
        // If re-casting Stone Aegis on same entity, replace prior visual so it stays crisp and non-stacked
        if (p.effectType() == CastingPackets.S2CSpellEffectPacket.TYPE_STONE_AEGIS
                || p.effectType() == CastingPackets.S2CSpellEffectPacket.TYPE_CRYSTAL_BASTION) {
            EFFECTS.removeIf(e -> e.type == p.effectType() && e.extraInt == p.extraInt());
        }
        float lifetime = switch (p.effectType()) {
            case CastingPackets.S2CSpellEffectPacket.TYPE_WIND_GUST -> 0.44F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_SLASH -> 0.60F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_FLASH_STEP -> 0.42F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_VITAL_BREATH -> 1.45F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_STONE_AEGIS -> Math.max(1.0F, p.primaryParam());
            case CastingPackets.S2CSpellEffectPacket.TYPE_FROST_RING -> 0.95F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_EMBER_SIGIL -> Math.max(1.0F, p.extraInt() / 20.0F);
            case CastingPackets.S2CSpellEffectPacket.TYPE_THUNDER_LANCE -> 0.44F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_FAULT -> 0.78F;
            case CastingPackets.S2CSpellEffectPacket.TYPE_GRAVITY_ANCHOR -> Math.max(1.5F, p.extraInt() / 20.0F);
            case CastingPackets.S2CSpellEffectPacket.TYPE_CRYSTAL_BASTION -> Math.max(1.5F, p.primaryParam());
            default -> 0.50F;
        };
        EFFECTS.add(new ActiveEffect(p, lifetime, System.nanoTime()));
    }

    public static void clearAll() {
        EFFECTS.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || EFFECTS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long now = System.nanoTime();
        EFFECTS.removeIf(e -> e.elapsed(now) > e.lifetime);
        if (EFFECTS.isEmpty()) return;

        float intensity = Math.max(0.25F, ClientConfig.effectIntensity());
        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean emitted = false;

        for (ActiveEffect fx : EFFECTS) {
            float el = fx.elapsed(now);
            boolean drawn = switch (fx.type) {
                case CastingPackets.S2CSpellEffectPacket.TYPE_WIND_GUST -> emitWindGust(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_SLASH -> emitRiftSlash(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_FLASH_STEP -> emitFlashStep(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_VITAL_BREATH -> emitVitalBreath(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_STONE_AEGIS -> emitStoneAegis(buf, mat, mc, fx, el, event.getPartialTick(), intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_FROST_RING -> emitFrostRing(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_EMBER_SIGIL -> emitEmberSigil(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_THUNDER_LANCE -> emitThunderLance(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_FAULT -> emitRiftFault(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_GRAVITY_ANCHOR -> emitGravityAnchor(buf, mat, fx, el, intensity);
                case CastingPackets.S2CSpellEffectPacket.TYPE_CRYSTAL_BASTION -> emitCrystalBastion(buf, mat, mc, fx, el, event.getPartialTick(), intensity);
                default -> false;
            };
            if (drawn) emitted = true;
        }

        if (emitted) {
            BufferUploader.drawWithShader(buf.end());
        } else {
            buf.end().release();
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        poseStack.popPose();
    }

    private static boolean emitWindGust(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / 0.42F, 0.0F, 1.0F);
        if (t >= 1.0F) return false;
        Vec3 O = fx.origin, F = fx.basis.getForward(), R = fx.basis.getRight(), U = fx.basis.getUp();
        float range = fx.primaryParam;

        for (int ring = 0; ring < 3; ring++) {
            float lt = Mth.clamp((elapsed - ring * 0.045F) / 0.34F, 0.0F, 1.0F);
            if (lt <= 0.0F || lt >= 1.0F) continue;
            float ease = 1.0F - (1.0F - lt) * (1.0F - lt);
            double dist = 0.75 + ease * (range - 0.6);
            double rad = 0.32 + ease * (1.35 + ring * 0.18);
            double thick = 0.095 * (1.0 - lt * 0.55);
            float alpha = (float) Math.sin(lt * Math.PI) * (0.48F - ring * 0.09F) * intensity;
            if (alpha <= 0.01F) continue;

            Vec3 center = O.add(F.scale(dist));
            for (int i = 0; i < 20; i++) {
                double a0 = (i / 20.0) * Math.PI * 2.0, a1 = ((i + 1) / 20.0) * Math.PI * 2.0;
                Vec3 d0 = R.scale(Math.cos(a0)).add(U.scale(Math.sin(a0)));
                Vec3 d1 = R.scale(Math.cos(a1)).add(U.scale(Math.sin(a1)));
                Vec3 p0 = center.add(d0.scale(rad)), p1 = center.add(d1.scale(rad));
                Vec3 b0 = p0.subtract(F.scale(thick * 2.4)).subtract(d0.scale(thick));
                Vec3 b1 = p1.subtract(F.scale(thick * 2.4)).subtract(d1.scale(thick));
                emitQuad(buf, mat, p0, p1, b1, b0, 0.82F, 0.98F, 0.96F, alpha, 0.82F, 0.98F, 0.96F, alpha,
                        0.55F, 0.92F, 0.90F, 0.0F, 0.55F, 0.92F, 0.90F, 0.0F);
            }
        }
        float ease = 1.0F - (1.0F - t) * (1.0F - t);
        float lineA = (float) Math.sin(t * Math.PI) * 0.56F * intensity;
        for (int s = 0; s < 7; s++) {
            double ang = (s / 7.0) * Math.PI * 2.0 + t * 0.9;
            Vec3 rad = R.scale(Math.cos(ang)).add(U.scale(Math.sin(ang)));
            Vec3 tan = R.scale(-Math.sin(ang)).add(U.scale(Math.cos(ang)));
            double headD = 0.6 + ease * range, tailD = Math.max(0.3, headD - 1.55);
            Vec3 head = O.add(F.scale(headD)).add(rad.scale(0.25 + (headD / range) * 1.45));
            Vec3 tail = O.add(F.scale(tailD)).add(rad.scale(0.16 + (tailD / range) * 1.05));
            Vec3 wOff = tan.scale(0.045);
            emitQuad(buf, mat, head.subtract(wOff), head.add(wOff), tail.add(wOff), tail.subtract(wOff),
                    0.92F, 1.0F, 0.98F, lineA, 0.92F, 1.0F, 0.98F, lineA, 0.60F, 0.92F, 0.92F, 0.0F, 0.60F, 0.92F, 0.92F, 0.0F);
        }
        return true;
    }

    private static boolean emitRiftSlash(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float sweepDur = 0.20F, totalDur = 0.58F;
        if (elapsed >= totalDur) return false;
        SeveranceGeometry g = fx.basis;
        float sweepFrac = Mth.clamp(elapsed / sweepDur, 0.0F, 1.0F);
        double frontF = Mth.lerp(1.0 - Math.pow(1.0 - sweepFrac, 2.4), g.getStartDistance(), g.getMaxDistance());
        float fade = elapsed <= sweepDur ? 1.0F : Mth.clamp(1.0F - (elapsed - sweepDur) / (totalDur - sweepDur), 0.0F, 1.0F);
        if (fade <= 0.01F) return false;

        Vec3 O = g.getOrigin(), F = g.getForward(), S = g.getSpanAxis(), N = g.getNormal();
        double halfSpan = g.getHalfSpan(), trailLen = Math.min(3.6, Math.max(0.8, frontF - g.getStartDistance()));
        float coreA = Mth.clamp(0.92F * fade * intensity, 0.0F, 1.0F);
        float haloA = Mth.clamp(0.46F * fade * intensity, 0.0F, 0.85F);

        for (int i = 0; i < 16; i++) {
            double c0 = (i / 16.0) * 2.0 - 1.0, c1 = ((i + 1) / 16.0) * 2.0 - 1.0;
            float t0 = (float) Math.max(0.0, 1.0 - c0 * c0), t1 = (float) Math.max(0.0, 1.0 - c1 * c1);
            double f0 = frontF + t0 * 0.72, f1 = frontF + t1 * 0.72;
            Vec3 p0 = pt(O, F, S, N, f0, c0 * halfSpan, 0), p1 = pt(O, F, S, N, f1, c1 * halfSpan, 0);
            Vec3 q0 = pt(O, F, S, N, Math.max(g.getStartDistance(), f0 - trailLen), c0 * halfSpan * 0.92, 0);
            Vec3 q1 = pt(O, F, S, N, Math.max(g.getStartDistance(), f1 - trailLen), c1 * halfSpan * 0.92, 0);
            emitQuad(buf, mat, p0, p1, q1, q0, 0.78F, 0.88F, 1.0F, haloA * t0, 0.78F, 0.88F, 1.0F, haloA * t1,
                    0.56F, 0.68F, 0.98F, 0.0F, 0.56F, 0.68F, 0.98F, 0.0F);
            Vec3 nOff = N.scale(0.065);
            emitQuad(buf, mat, p0.subtract(nOff), p1.subtract(nOff), p1.add(nOff), p0.add(nOff),
                    1.0F, 1.0F, 1.0F, coreA * t0, 1.0F, 1.0F, 1.0F, coreA * t1, 1.0F, 1.0F, 1.0F, coreA * t1, 1.0F, 1.0F, 1.0F, coreA * t0);
        }
        return true;
    }

    private static boolean emitFlashStep(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        float fade = (1.0F - t) * (1.0F - t) * intensity;
        if (fade <= 0.01F) return false;
        Vec3 a = fx.origin, b = fx.target;
        Vec3 R = fx.basis.getRight(), U = fx.basis.getUp();
        // Crisp spatial phase ribbons connecting start -> arrival
        for (int k = 0; k < 2; k++) {
            Vec3 off = (k == 0 ? R : U).scale(0.22 * (1.0 - t * 0.5));
            emitQuad(buf, mat, a.subtract(off), a.add(off), b.add(off), b.subtract(off),
                    0.75F, 0.95F, 1.0F, fade * 0.25F, 0.75F, 0.95F, 1.0F, fade * 0.25F,
                    0.95F, 1.0F, 1.0F, fade * 0.85F, 0.95F, 1.0F, 1.0F, fade * 0.85F);
        }
        emitHorizRing(buf, mat, a, 0.45 + t * 0.85, 0.07, 6, 0.65F, 0.92F, 1.0F, fade * 0.65F, elapsed * 3.0);
        emitHorizRing(buf, mat, b, 0.35 + t * 1.15, 0.09, 6, 0.88F, 0.98F, 1.0F, fade * 0.85F, -elapsed * 4.0);
        return true;
    }

    private static boolean emitVitalBreath(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        float env = (float) Math.sin(t * Math.PI) * intensity;
        if (env <= 0.01F) return false;
        // Soft emerald & antique-gold geometric rings rising gracefully around caster
        for (int i = 0; i < 3; i++) {
            double y = fx.origin.y + 0.15 + t * 1.75 + i * 0.35;
            double rad = 0.78 + Math.sin(t * Math.PI + i) * 0.26;
            boolean gold = (i == 1);
            emitHorizRing(buf, mat, new Vec3(fx.origin.x, y, fx.origin.z), rad, 0.065, 6,
                    gold ? 0.96F : 0.45F, gold ? 0.88F : 0.96F, gold ? 0.45F : 0.62F,
                    env * (0.72F - i * 0.12F), elapsed * (gold ? -1.4 : 1.1) + i);
        }
        // 6 slender rising emerald-gold light lines
        for (int i = 0; i < 6; i++) {
            double ang = (i / 6.0) * Math.PI * 2.0 + elapsed * 0.8;
            double r = 0.92;
            Vec3 base = new Vec3(fx.origin.x + Math.cos(ang) * r, fx.origin.y + 0.1, fx.origin.z + Math.sin(ang) * r);
            Vec3 top = base.add(0.0, 0.6 + t * 1.4, 0.0);
            Vec3 w = new Vec3(-Math.sin(ang) * 0.03, 0.0, Math.cos(ang) * 0.03);
            emitQuad(buf, mat, base.subtract(w), base.add(w), top.add(w), top.subtract(w),
                    0.55F, 0.98F, 0.68F, env * 0.65F, 0.55F, 0.98F, 0.68F, env * 0.65F,
                    0.98F, 0.92F, 0.50F, 0.0F, 0.98F, 0.92F, 0.50F, 0.0F);
        }
        return true;
    }

    private static boolean emitStoneAegis(BufferBuilder buf, Matrix4f mat, Minecraft mc, ActiveEffect fx,
                                          float elapsed, float partialTick, float intensity) {
        Entity owner = mc.level != null ? mc.level.getEntity(fx.extraInt) : null;
        Vec3 center = owner != null ? owner.getPosition(partialTick).add(0.0, 0.95, 0.0) : fx.origin;
        // Stop rendering early if local player's Stone Aegis shield broke!
        if (mc.player != null && owner == mc.player && com.grimoire.client.ClientHunterData.getProfile().getActiveShieldHp() <= 0.01F && elapsed > 0.25F) {
            return false;
        }
        float fade = Mth.clamp(Math.min(elapsed / 0.16F, (fx.lifetime - elapsed) / 0.35F), 0.0F, 1.0F) * intensity;
        if (fade <= 0.01F) return false;

        // 6 tangible orbiting faceted basalt-amber rock shield plates + hexagonal ward line
        double orbitR = 1.08;
        for (int i = 0; i < 6; i++) {
            double ang = (i / 6.0) * Math.PI * 2.0 + elapsed * 1.15;
            Vec3 radial = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
            Vec3 tangent = new Vec3(-Math.sin(ang), 0.0, Math.cos(ang));
            double bob = Math.sin(elapsed * 3.0 + i * 1.1) * 0.10;
            Vec3 c = center.add(radial.scale(orbitR)).add(0.0, bob, 0.0);
            Vec3 hw = tangent.scale(0.24);
            Vec3 hh = new Vec3(0.0, 0.34, 0.0);
            emitQuad(buf, mat, c.subtract(hw).subtract(hh), c.add(hw).subtract(hh), c.add(hw).add(hh), c.subtract(hw).add(hh),
                    0.82F, 0.64F, 0.38F, fade * 0.42F, 0.82F, 0.64F, 0.38F, fade * 0.42F,
                    0.96F, 0.80F, 0.50F, fade * 0.58F, 0.96F, 0.80F, 0.50F, fade * 0.58F);
        }
        emitHorizRing(buf, mat, center.add(0.0, -0.35, 0.0), orbitR * 0.96, 0.045, 6, 0.92F, 0.74F, 0.42F, fade * 0.62F, elapsed * 1.15);
        emitHorizRing(buf, mat, center.add(0.0, 0.35, 0.0), orbitR * 0.96, 0.045, 6, 0.92F, 0.74F, 0.42F, fade * 0.62F, elapsed * 1.15);
        return true;
    }

    private static boolean emitFrostRing(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        float ease = 1.0F - (float) Math.pow(1.0 - t, 2.2);
        float fade = (1.0F - t * t) * intensity;
        if (fade <= 0.01F) return false;
        double maxR = fx.primaryParam;
        double curR = 0.45 + ease * (maxR - 0.45);

        // Expanding crystalline frost crown + frosted ground lattice hexagram
        emitHorizRing(buf, mat, fx.origin.add(0.0, 0.14, 0.0), curR, 0.18, 12, 0.62F, 0.90F, 1.0F, fade * 0.78F, t * 0.6);
        emitHorizRing(buf, mat, fx.origin.add(0.0, 0.42, 0.0), curR * 0.82, 0.08, 6, 0.88F, 0.97F, 1.0F, fade * 0.85F, -t * 0.9);
        // 6 radial ice-crystal spokes along the ground
        for (int i = 0; i < 6; i++) {
            double ang = (i / 6.0) * Math.PI * 2.0;
            Vec3 d = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
            Vec3 w = new Vec3(-Math.sin(ang) * 0.06, 0.0, Math.cos(ang) * 0.06);
            Vec3 a = fx.origin.add(0.0, 0.08, 0.0).add(d.scale(0.35));
            Vec3 b = fx.origin.add(0.0, 0.08, 0.0).add(d.scale(curR));
            emitQuad(buf, mat, a.subtract(w), a.add(w), b.add(w), b.subtract(w),
                    0.85F, 0.96F, 1.0F, fade * 0.68F, 0.85F, 0.96F, 1.0F, fade * 0.68F,
                    0.50F, 0.85F, 1.0F, fade * 0.25F, 0.50F, 0.85F, 1.0F, fade * 0.25F);
        }
        return true;
    }

    private static boolean emitEmberSigil(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float fade = Mth.clamp(Math.min(elapsed / 0.20F, (fx.lifetime - elapsed) / 0.45F), 0.0F, 1.0F) * intensity;
        if (fade <= 0.01F) return false;
        double r = fx.primaryParam;
        float pulse = 0.78F + 0.22F * Mth.sin(elapsed * 6.28F);

        // Twin counter-rotating crimson-gold inscribed rune circles
        emitHorizRing(buf, mat, fx.origin, r, 0.14, 18, 1.0F, 0.42F, 0.15F, fade * 0.78F * pulse, elapsed * 0.55);
        emitHorizRing(buf, mat, fx.origin.add(0.0, 0.04, 0.0), r * 0.68, 0.09, 6, 1.0F, 0.76F, 0.28F, fade * 0.82F * pulse, -elapsed * 0.85);
        // 6 subtle rising ember geometric columns at hex vertices
        for (int i = 0; i < 6; i++) {
            double ang = (i / 6.0) * Math.PI * 2.0 + elapsed * 0.4;
            Vec3 base = fx.origin.add(Math.cos(ang) * r * 0.85, 0.02, Math.sin(ang) * r * 0.85);
            Vec3 top = base.add(0.0, 0.85 + 0.35 * Math.sin(elapsed * 4.5 + i), 0.0);
            Vec3 w = new Vec3(-Math.sin(ang) * 0.05, 0.0, Math.cos(ang) * 0.05);
            emitQuad(buf, mat, base.subtract(w), base.add(w), top.add(w), top.subtract(w),
                    1.0F, 0.55F, 0.18F, fade * 0.70F, 1.0F, 0.55F, 0.18F, fade * 0.70F,
                    1.0F, 0.85F, 0.35F, 0.0F, 1.0F, 0.85F, 0.35F, 0.0F);
        }
        return true;
    }

    private static boolean emitThunderLance(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        float fade = (float) Math.pow(1.0 - t, 1.6) * intensity;
        if (fade <= 0.01F) return false;
        Vec3 start = fx.origin, end = fx.target;
        Vec3 R = fx.basis.getRight(), U = fx.basis.getUp();
        int segs = 14;
        Vec3 prev = start;
        for (int i = 1; i <= segs; i++) {
            double u = i / (double) segs;
            Vec3 base = start.lerp(end, u);
            double jitterScale = (i < segs) ? (0.28 * Math.sin(u * Math.PI)) : 0.0;
            double jx = Math.sin(i * 4.7 + fx.castId * 2.3) * jitterScale;
            double jy = Math.cos(i * 6.1 + fx.castId * 1.7) * jitterScale;
            Vec3 curr = base.add(R.scale(jx)).add(U.scale(jy));

            // Bright electric-gold outer glow + razor white core
            for (int k = 0; k < 2; k++) {
                Vec3 axis = (k == 0 ? R : U);
                Vec3 haloOff = axis.scale(0.16 * (1.0 - t * 0.4));
                emitQuad(buf, mat, prev.subtract(haloOff), curr.subtract(haloOff), curr.add(haloOff), prev.add(haloOff),
                        0.68F, 0.88F, 1.0F, fade * 0.48F, 1.0F, 0.92F, 0.48F, fade * 0.48F,
                        1.0F, 0.92F, 0.48F, fade * 0.48F, 0.68F, 0.88F, 1.0F, fade * 0.48F);
                Vec3 coreOff = axis.scale(0.055);
                emitQuad(buf, mat, prev.subtract(coreOff), curr.subtract(coreOff), curr.add(coreOff), prev.add(coreOff),
                        1.0F, 1.0F, 1.0F, fade, 1.0F, 1.0F, 1.0F, fade, 1.0F, 1.0F, 1.0F, fade, 1.0F, 1.0F, 1.0F, fade);
            }
            prev = curr;
        }
        return true;
    }

    // 9. Rift Fault (裂空·断层): Broader, stabilized twin-edged 18m spatial fault blade + refraction ribbon
    private static boolean emitRiftFault(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / 0.78F, 0.0F, 1.0F);
        if (t >= 1.0F) return false;
        float fade = (1.0F - t * t) * intensity;
        Vec3 O = fx.origin, F = fx.basis.getForward(), S = fx.basis.getSpanAxis(), N = fx.basis.getNormal();
        double dist = Math.max(2.0, fx.primaryParam);
        double front = Math.min(dist, 1.2 + Math.min(1.0F, t * 4.5F) * dist);
        double halfSpan = 2.65 * (0.75 + 0.25 * Math.sin(t * Math.PI));

        // Luminous silver-violet spatial fault plane
        Vec3 p0 = pt(O, F, S, N, 1.0, -halfSpan, 0.0);
        Vec3 p1 = pt(O, F, S, N, front, -halfSpan * 0.85, 0.0);
        Vec3 p2 = pt(O, F, S, N, front, halfSpan * 0.85, 0.0);
        Vec3 p3 = pt(O, F, S, N, 1.0, halfSpan, 0.0);
        emitQuad(buf, mat, p0, p1, p2, p3,
                0.76F, 0.86F, 1.0F, fade * 0.45F, 0.92F, 0.96F, 1.0F, fade * 0.82F,
                0.92F, 0.96F, 1.0F, fade * 0.82F, 0.76F, 0.86F, 1.0F, fade * 0.45F);

        // Twin razor-sharp parallel fracture edges offset along plane normal N
        for (int side = -1; side <= 1; side += 2) {
            double nOff = side * (0.14 + t * 0.16);
            Vec3 e0 = pt(O, F, S, N, 1.0, -0.35, nOff);
            Vec3 e1 = pt(O, F, S, N, front, -0.15, nOff);
            Vec3 e2 = pt(O, F, S, N, front, 0.15, nOff);
            Vec3 e3 = pt(O, F, S, N, 1.0, 0.35, nOff);
            emitQuad(buf, mat, e0, e1, e2, e3,
                    1.0F, 1.0F, 1.0F, fade, 0.78F, 0.65F, 1.0F, fade * 0.92F,
                    0.78F, 0.65F, 1.0F, fade * 0.92F, 1.0F, 1.0F, 1.0F, fade);
        }
        return true;
    }

    // 10. Gravity Anchor (重锚): Contracting deep-violet concentric rings + inward implosion spire
    private static boolean emitGravityAnchor(BufferBuilder buf, Matrix4f mat, ActiveEffect fx, float elapsed, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        if (t >= 1.0F) return false;
        float rMax = fx.primaryParam;
        float fade = (t < 0.85F ? 0.92F : (1.0F - (t - 0.85F) / 0.15F)) * intensity;
        Vec3 c = fx.origin;

        // Outer boundary ring on ground
        emitHorizRing(buf, mat, c.add(0.0, 0.08, 0.0), rMax, 0.16, 28,
                0.56F, 0.34F, 0.98F, fade * 0.75F, elapsed * 0.9);
        // Two continuously inward-contracting pull rings!
        for (int i = 0; i < 2; i++) {
            float phase = (elapsed * 1.1F + i * 0.5F) % 1.0F;
            double rad = rMax * (1.0 - phase * 0.86);
            emitHorizRing(buf, mat, c.add(0.0, 0.25 + phase * 1.1, 0.0), rad, 0.11, 24,
                    0.82F, 0.68F, 1.0F, fade * (1.0F - phase * 0.35F), -elapsed * 1.6);
        }
        // Central gravity anchor obelisk beam intensifying toward final implosion
        double coreW = 0.22 + (t > 0.85F ? (t - 0.85F) * 5.0 : 0.0);
        double coreH = 3.2;
        for (int k = 0; k < 2; k++) {
            Vec3 ax = (k == 0) ? new Vec3(coreW, 0, 0) : new Vec3(0, 0, coreW);
            emitQuad(buf, mat, c.subtract(ax), c.add(ax), c.add(ax).add(0, coreH, 0), c.subtract(ax).add(0, coreH, 0),
                    0.70F, 0.42F, 1.0F, fade * 0.85F, 0.70F, 0.42F, 1.0F, fade * 0.85F,
                    0.95F, 0.90F, 1.0F, fade * 0.25F, 0.95F, 0.90F, 1.0F, fade * 0.25F);
        }
        return true;
    }

    // 11. Crystal Bastion (晶脉壁垒): Orbiting geometric sapphire-amethyst crystal prism dome + pulse ring
    private static boolean emitCrystalBastion(BufferBuilder buf, Matrix4f mat, Minecraft mc, ActiveEffect fx,
                                              float elapsed, float partialTick, float intensity) {
        float t = Mth.clamp(elapsed / fx.lifetime, 0.0F, 1.0F);
        if (t >= 1.0F) return false;
        Entity ent = mc.level != null ? mc.level.getEntity(fx.extraInt) : null;
        Vec3 center = (ent != null)
                ? new Vec3(Mth.lerp(partialTick, ent.xo, ent.getX()),
                Mth.lerp(partialTick, ent.yo, ent.getY()) + 1.0,
                Mth.lerp(partialTick, ent.zo, ent.getZ()))
                : fx.origin;
        float fade = (t < 0.85F ? 0.82F : (1.0F - (t - 0.85F) / 0.15F) * 0.82F) * intensity;

        // Initial knockback crystal pulse ring on activation (first 0.4s)
        if (elapsed < 0.42F) {
            float pt = elapsed / 0.42F;
            emitHorizRing(buf, mat, center.add(0, -0.6, 0), 0.9 + pt * 3.8, 0.22, 24,
                    0.52F, 0.86F, 1.0F, (1.0F - pt) * 0.90F * intensity, elapsed * 2.0);
        }

        // 6 orbiting faceted crystal bastion panels around the caster
        int facets = 6;
        double orbitR = 1.15;
        for (int i = 0; i < facets; i++) {
            double ang = elapsed * 1.35 + i * (Math.PI * 2.0 / facets);
            Vec3 radial = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
            Vec3 tang = new Vec3(-Math.sin(ang), 0.0, Math.cos(ang));
            Vec3 pc = center.add(radial.scale(orbitR));
            Vec3 v0 = pc.add(tang.scale(-0.32)).add(0.0, -0.58, 0.0);
            Vec3 v1 = pc.add(tang.scale(0.32)).add(0.0, -0.58, 0.0);
            Vec3 v2 = pc.add(tang.scale(0.24)).add(0.0, 0.62, 0.0);
            Vec3 v3 = pc.add(tang.scale(-0.24)).add(0.0, 0.62, 0.0);
            emitQuad(buf, mat, v0, v1, v2, v3,
                    0.45F, 0.80F, 1.0F, fade * 0.52F, 0.68F, 0.55F, 1.0F, fade * 0.52F,
                    0.85F, 0.95F, 1.0F, fade * 0.72F, 0.85F, 0.95F, 1.0F, fade * 0.72F);
        }
        emitHorizRing(buf, mat, center.add(0, -0.55, 0), orbitR, 0.08, 20, 0.55F, 0.88F, 1.0F, fade * 0.7F, -elapsed);
        emitHorizRing(buf, mat, center.add(0, 0.55, 0), orbitR * 0.92, 0.08, 20, 0.76F, 0.62F, 1.0F, fade * 0.7F, elapsed);
        return true;
    }

    private static void emitHorizRing(BufferBuilder buf, Matrix4f mat, Vec3 center, double radius, double halfW,
                                      int segs, float r, float g, float b, float a, double rotOffset) {
        double inner = Math.max(0.05, radius - halfW);
        double outer = radius + halfW;
        for (int i = 0; i < segs; i++) {
            double a0 = rotOffset + (i / (double) segs) * Math.PI * 2.0;
            double a1 = rotOffset + ((i + 1) / (double) segs) * Math.PI * 2.0;
            Vec3 in0 = center.add(Math.cos(a0) * inner, 0.0, Math.sin(a0) * inner);
            Vec3 in1 = center.add(Math.cos(a1) * inner, 0.0, Math.sin(a1) * inner);
            Vec3 out1 = center.add(Math.cos(a1) * outer, 0.0, Math.sin(a1) * outer);
            Vec3 out0 = center.add(Math.cos(a0) * outer, 0.0, Math.sin(a0) * outer);
            emitQuad(buf, mat, in0, in1, out1, out0, r, g, b, a, r, g, b, a, r, g, b, a * 0.35F, r, g, b, a * 0.35F);
        }
    }

    private static Vec3 pt(Vec3 O, Vec3 F, Vec3 S, Vec3 N, double f, double s, double n) {
        return new Vec3(O.x + F.x * f + S.x * s + N.x * n, O.y + F.y * f + S.y * s + N.y * n, O.z + F.z * f + S.z * s + N.z * n);
    }

    private static void emitQuad(BufferBuilder buf, Matrix4f mat, Vec3 v0, Vec3 v1, Vec3 v2, Vec3 v3,
                                 float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1,
                                 float r2, float g2, float b2, float a2, float r3, float g3, float b3, float a3) {
        buf.vertex(mat, (float) v0.x, (float) v0.y, (float) v0.z).color(r0, g0, b0, a0).endVertex();
        buf.vertex(mat, (float) v1.x, (float) v1.y, (float) v1.z).color(r1, g1, b1, a1).endVertex();
        buf.vertex(mat, (float) v2.x, (float) v2.y, (float) v2.z).color(r2, g2, b2, a2).endVertex();
        buf.vertex(mat, (float) v3.x, (float) v3.y, (float) v3.z).color(r3, g3, b3, a3).endVertex();
    }

    private static final class ActiveEffect {
        final byte type;
        final int castId;
        final Vec3 origin, target;
        final int extraInt;
        final float primaryParam;
        final float lifetime;
        final long startNanos;
        final SeveranceGeometry basis;

        ActiveEffect(CastingPackets.S2CSpellEffectPacket p, float lifetime, long startNanos) {
            this.type = p.effectType();
            this.castId = p.castId();
            this.origin = new Vec3(p.originX(), p.originY(), p.originZ());
            this.target = new Vec3(p.targetX(), p.targetY(), p.targetZ());
            this.extraInt = p.extraInt();
            this.primaryParam = p.primaryParam();
            this.lifetime = lifetime;
            this.startNanos = startNanos;
            SeveranceAngle ang = (p.effectType() == CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_SLASH
                    || p.effectType() == CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_FAULT)
                    ? SeveranceAngle.byId(p.extraInt()) : SeveranceAngle.HORIZONTAL;
            this.basis = new SeveranceGeometry(this.origin, p.yaw(), p.pitch(), ang, 0.9, Math.max(2.0, p.primaryParam()), 4.6, 1.45);
        }

        float elapsed(long now) {
            return (float) ((now - startNanos) * 1.0e-9);
        }
    }
}
