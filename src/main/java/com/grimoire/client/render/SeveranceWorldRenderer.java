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
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Independent 3D world-space cutting plane renderer for World Severance (v0.3.0).
 *
 * Shares the EXACT SeveranceGeometry locked on the server so visual plane, terrain severing,
 * and entity execution align 1:1 across the entire effective view distance.
 * Properly honors world depth occlusion (depth test ON, depth write OFF) and works cleanly
 * both with Oculus + Complementary Reimagined shaders ON and with vanilla rendering.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SeveranceWorldRenderer {
    private static final int MAX_ACTIVE_SLASHES = 12;
    private static final int MAX_SHARDS_PER_CAST = 112;
    private static final int MAX_GLOBAL_SHARDS = 288;
    private static final int MAX_GLOW_MARKS_PER_CAST = 96;
    private static final float TOTAL_VISUAL_LIFETIME_SEC = 2.80F;
    private static final float CROSS_SECTION_GLOW_LIFETIME_SEC = 1.95F;

    private static final List<WorldSlashEffect> ACTIVE_SLASHES = new ArrayList<>();
    private static final List<DebrisShard> ACTIVE_SHARDS = new ArrayList<>();
    private static final Random RNG = new Random();

    private SeveranceWorldRenderer() {}

    public static void spawnSlash(CastingPackets.S2CSeveranceVisualPacket packet) {
        if (ACTIVE_SLASHES.size() >= MAX_ACTIVE_SLASHES) {
            ACTIVE_SLASHES.remove(0);
        }
        SeveranceGeometry geom = new SeveranceGeometry(
                new Vec3(packet.originX(), packet.originY(), packet.originZ()),
                packet.lockedYaw(),
                packet.lockedPitch(),
                SeveranceAngle.byId(packet.angleId()),
                packet.startDistance(),
                packet.maxDistance(),
                packet.totalSpan(),
                packet.thickness()
        );
        ACTIVE_SLASHES.add(new WorldSlashEffect(packet.castId(), geom, packet.propagationSeconds()));
    }

    public static void updateSlashProgress(CastingPackets.S2CSeveranceProgressPacket packet) {
        for (WorldSlashEffect effect : ACTIVE_SLASHES) {
            if (effect.castId == packet.castId()) {
                effect.onServerProgress(packet.currentForward(), packet.sampleXYZ());
                break;
            }
        }
    }

    public static void clearAll() {
        ACTIVE_SLASHES.clear();
        ACTIVE_SHARDS.clear();
    }

    public static void tickClient() {
        if (!ACTIVE_SHARDS.isEmpty()) {
            Iterator<DebrisShard> it = ACTIVE_SHARDS.iterator();
            while (it.hasNext()) {
                DebrisShard shard = it.next();
                shard.prevX = shard.x;
                shard.prevY = shard.y;
                shard.prevZ = shard.z;
                shard.vy -= 0.042;
                shard.x += shard.vx;
                shard.y += shard.vy;
                shard.z += shard.vz;
                shard.vx *= 0.96;
                shard.vz *= 0.96;
                shard.ageTicks++;
                if (shard.ageTicks >= shard.maxAgeTicks) {
                    it.remove();
                }
            }
        }

        long now = System.nanoTime();
        ACTIVE_SLASHES.removeIf(s -> s.getElapsedSeconds(now) > TOTAL_VISUAL_LIFETIME_SEC + 0.5F);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (ACTIVE_SLASHES.isEmpty() && ACTIVE_SHARDS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        float intensity = Math.max(0.15F, ClientConfig.effectIntensity());
        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick();
        long nowNanos = System.nanoTime();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        // Depth test ON, depth write OFF -> walls and terrain properly occlude the 3D cutting plane
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean hasAdditiveQuads = false;

        for (WorldSlashEffect slash : ACTIVE_SLASHES) {
            float elapsed = slash.getElapsedSeconds(nowNanos);
            if (elapsed < 0.0F || elapsed > TOTAL_VISUAL_LIFETIME_SEC) {
                continue;
            }
            if (emitSlashWaveGeometry(buf, mat, slash, elapsed, intensity)) {
                hasAdditiveQuads = true;
            }
            if (emitCrossSectionGlowMarks(buf, mat, slash, nowNanos, intensity)) {
                hasAdditiveQuads = true;
            }
        }

        if (hasAdditiveQuads) {
            BufferUploader.drawWithShader(buf.end());
        } else {
            buf.end().release();
        }

        if (!ACTIVE_SHARDS.isEmpty()) {
            RenderSystem.defaultBlendFunc();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Vec3 right = new Vec3(event.getCamera().getLeftVector()).scale(-1.0);
            Vec3 up = new Vec3(event.getCamera().getUpVector());
            for (DebrisShard shard : ACTIVE_SHARDS) {
                emitDebrisBillboard(buf, mat, shard, partialTick, right, up);
            }
            BufferUploader.drawWithShader(buf.end());
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        poseStack.popPose();
    }

    private static boolean emitSlashWaveGeometry(
            BufferBuilder buf,
            Matrix4f mat,
            WorldSlashEffect slash,
            float elapsed,
            float intensity
    ) {
        SeveranceGeometry g = slash.geometry;
        float propTime = Math.max(0.28F, slash.propagationSeconds);
        float timeFrac = Mth.clamp(elapsed / propTime, 0.0F, 1.0F);
        // Fast visual sweep across the entire visible cutting plane while terrain cleaves smoothly behind it
        double timeForward = Mth.lerp(1.0 - Math.pow(1.0 - timeFrac, 2.2), g.getStartDistance(), g.getMaxDistance());
        double waveFrontF = slash.hasServerProgress
                ? Math.max(timeForward, slash.smoothedServerForward)
                : timeForward;

        float waveFade = elapsed <= propTime
                ? 1.0F
                : Mth.clamp(1.0F - (elapsed - propTime) / 0.72F, 0.0F, 1.0F);
        if (waveFade <= 0.01F) {
            return false;
        }

        // Visual ribbon spans the full visible scene (bounded cleanly at 180m half-span for crisp detail)
        double visualHalfSpan = Math.min(g.getHalfSpan(), Math.max(96.0, g.getMaxDistance() * 0.95));
        double trailLen = Math.min(32.0, Math.max(3.0, waveFrontF - g.getStartDistance()));

        Vec3 F = g.getForward();
        Vec3 S = g.getSpanAxis();
        Vec3 N = g.getNormal();
        Vec3 O = g.getOrigin();

        // 48-segment high-resolution jagged silver energy wavefront across the massive vista
        final int segments = 48;
        double[] sCoords = new double[segments + 1];
        double[] fJitter = new double[segments + 1];
        double[] nJitter = new double[segments + 1];

        for (int i = 0; i <= segments; i++) {
            double u = (double) i / segments;
            double centered = u * 2.0 - 1.0;
            sCoords[i] = centered * visualHalfSpan;
            double arc = (1.0 - centered * centered) * 3.8;
            double jag = Math.sin(i * 2.3 + slash.castId * 1.3) * 0.65 + Math.cos(i * 5.7 + elapsed * 13.0) * 0.28;
            double edgeTaper = 1.0 - Math.pow(Math.abs(centered), 3.0);
            fJitter[i] = (arc + jag) * edgeTaper;
            nJitter[i] = Math.sin(i * 4.1 + slash.castId) * 0.20 * edgeTaper;
        }

        float coreAlpha = Mth.clamp(0.95F * waveFade * intensity, 0.0F, 1.0F);
        float glowAlpha = Mth.clamp(0.50F * waveFade * intensity, 0.0F, 0.88F);
        float veilAlpha = Mth.clamp(0.24F * waveFade * intensity, 0.0F, 0.58F);

        for (int i = 0; i < segments; i++) {
            double u0 = Math.abs((double) i / segments * 2.0 - 1.0);
            double u1 = Math.abs((double) (i + 1) / segments * 2.0 - 1.0);
            float endFade0 = (float) Mth.clamp(1.0 - Math.pow(u0, 4.0), 0.0, 1.0);
            float endFade1 = (float) Mth.clamp(1.0 - Math.pow(u1, 4.0), 0.0, 1.0);

            double f0 = waveFrontF + fJitter[i];
            double f1 = waveFrontF + fJitter[i + 1];

            Vec3 p0 = point(O, F, S, N, f0, sCoords[i], nJitter[i]);
            Vec3 p1 = point(O, F, S, N, f1, sCoords[i + 1], nJitter[i + 1]);

            // 1. Planar trailing spatial afterimage veil along exact cutting plane
            Vec3 t0 = point(O, F, S, N, Math.max(g.getStartDistance(), f0 - trailLen), sCoords[i], nJitter[i] * 0.4);
            Vec3 t1 = point(O, F, S, N, Math.max(g.getStartDistance(), f1 - trailLen), sCoords[i + 1], nJitter[i + 1] * 0.4);
            emitQuad(buf, mat,
                    p0, p1, t1, t0,
                    0.76F, 0.89F, 1.0F, veilAlpha * endFade0,
                    0.76F, 0.89F, 1.0F, veilAlpha * endFade1,
                    0.50F, 0.70F, 0.98F, 0.0F,
                    0.50F, 0.70F, 0.98F, 0.0F
            );

            // 2. Soft silver-blue outer halo ribbons (crossed along N and F for visibility from any view angle)
            double haloThick = 0.95;
            emitRibbonSegment(buf, mat, p0, p1, N, haloThick,
                    0.66F, 0.84F, 1.0F, glowAlpha * endFade0, glowAlpha * endFade1);
            emitRibbonSegment(buf, mat, p0, p1, F, haloThick * 1.55,
                    0.66F, 0.84F, 1.0F, glowAlpha * 0.82F * endFade0, glowAlpha * 0.82F * endFade1);

            // 3. Razor-bright pure white energy core
            double coreThick = 0.22;
            emitRibbonSegment(buf, mat, p0, p1, N, coreThick,
                    1.0F, 1.0F, 1.0F, coreAlpha * endFade0, coreAlpha * endFade1);
            emitRibbonSegment(buf, mat, p0, p1, F, coreThick * 2.2,
                    1.0F, 1.0F, 1.0F, coreAlpha * endFade0, coreAlpha * endFade1);
        }

        // Subtle luminous planar horizon veil lingering along the severed chasm for 1.8s
        float seamFade = Mth.clamp(1.0F - elapsed / 1.85F, 0.0F, 1.0F);
        if (seamFade > 0.02F) {
            Vec3 nearL = point(O, F, S, N, g.getStartDistance(), -visualHalfSpan * 0.88, 0.0);
            Vec3 nearR = point(O, F, S, N, g.getStartDistance(), visualHalfSpan * 0.88, 0.0);
            Vec3 farR = point(O, F, S, N, waveFrontF, visualHalfSpan * 0.88, 0.0);
            Vec3 farL = point(O, F, S, N, waveFrontF, -visualHalfSpan * 0.88, 0.0);
            float seamA = 0.085F * seamFade * seamFade * intensity;
            emitQuad(buf, mat,
                    nearL, nearR, farR, farL,
                    0.75F, 0.89F, 1.0F, seamA,
                    0.75F, 0.89F, 1.0F, seamA,
                    0.82F, 0.93F, 1.0F, seamA * 0.55F,
                    0.82F, 0.93F, 1.0F, seamA * 0.55F
            );
        }

        return true;
    }

    private static boolean emitCrossSectionGlowMarks(
            BufferBuilder buf,
            Matrix4f mat,
            WorldSlashEffect slash,
            long nowNanos,
            float intensity
    ) {
        if (slash.glowMarks.isEmpty()) return false;
        SeveranceGeometry g = slash.geometry;
        Vec3 F = g.getForward();
        Vec3 S = g.getSpanAxis();
        Vec3 N = g.getNormal();
        boolean emitted = false;

        for (CrossSectionGlowMark mark : slash.glowMarks) {
            float age = (float) ((nowNanos - mark.spawnNanos) * 1.0e-9);
            if (age < 0.0F || age > CROSS_SECTION_GLOW_LIFETIME_SEC) continue;

            float life = 1.0F - (age / CROSS_SECTION_GLOW_LIFETIME_SEC);
            float shimmer = 0.80F + 0.20F * (float) Math.sin(age * 9.0F + mark.phase);
            float alpha = life * life * 0.36F * shimmer * intensity;
            if (alpha <= 0.008F) continue;

            double wallOffset = g.getHalfThickness() - 0.12;
            double sz = mark.size;
            for (int side = -1; side <= 1; side += 2) {
                Vec3 c = mark.pos.add(N.scale(side * wallOffset));
                Vec3 df = F.scale(sz * 1.35);
                Vec3 ds = S.scale(sz * 0.55);
                Vec3 a0 = c.subtract(df).subtract(ds);
                Vec3 a1 = c.add(df).subtract(ds);
                Vec3 a2 = c.add(df).add(ds);
                Vec3 a3 = c.subtract(df).add(ds);
                emitQuad(buf, mat,
                        a0, a1, a2, a3,
                        0.82F, 0.92F, 1.0F, alpha,
                        0.82F, 0.92F, 1.0F, alpha,
                        0.72F, 0.85F, 1.0F, alpha * 0.5F,
                        0.72F, 0.85F, 1.0F, alpha * 0.5F
                );
                emitted = true;
            }
        }
        return emitted;
    }

    private static void emitDebrisBillboard(
            BufferBuilder buf,
            Matrix4f mat,
            DebrisShard shard,
            float partialTick,
            Vec3 camRight,
            Vec3 camUp
    ) {
        double ix = Mth.lerp(partialTick, shard.prevX, shard.x);
        double iy = Mth.lerp(partialTick, shard.prevY, shard.y);
        double iz = Mth.lerp(partialTick, shard.prevZ, shard.z);
        float life = 1.0F - ((shard.ageTicks + partialTick) / shard.maxAgeTicks);
        float alpha = Mth.clamp(life * 0.85F, 0.0F, 0.85F);
        float s = shard.size * (0.55F + 0.45F * life);

        Vec3 r = camRight.scale(s);
        Vec3 u = camUp.scale(s);

        buf.vertex(mat, (float) (ix - r.x - u.x), (float) (iy - r.y - u.y), (float) (iz - r.z - u.z))
                .color(shard.r, shard.g, shard.b, alpha).endVertex();
        buf.vertex(mat, (float) (ix + r.x - u.x), (float) (iy + r.y - u.y), (float) (iz + r.z - u.z))
                .color(shard.r, shard.g, shard.b, alpha).endVertex();
        buf.vertex(mat, (float) (ix + r.x + u.x), (float) (iy + r.y + u.y), (float) (iz + r.z + u.z))
                .color(shard.r, shard.g, shard.b, alpha).endVertex();
        buf.vertex(mat, (float) (ix - r.x + u.x), (float) (iy - r.y + u.y), (float) (iz - r.z + u.z))
                .color(shard.r, shard.g, shard.b, alpha).endVertex();
    }

    private static void emitRibbonSegment(
            BufferBuilder buf, Matrix4f mat,
            Vec3 p0, Vec3 p1, Vec3 widthAxis, double halfWidth,
            float r, float g, float b, float a0, float a1
    ) {
        Vec3 off = widthAxis.scale(halfWidth);
        emitQuad(buf, mat,
                p0.subtract(off), p1.subtract(off), p1.add(off), p0.add(off),
                r, g, b, a0, r, g, b, a1, r, g, b, a1, r, g, b, a0
        );
    }

    private static void emitQuad(
            BufferBuilder buf, Matrix4f mat,
            Vec3 v0, Vec3 v1, Vec3 v2, Vec3 v3,
            float r0, float g0, float b0, float a0,
            float r1, float g1, float b1, float a1,
            float r2, float g2, float b2, float a2,
            float r3, float g3, float b3, float a3
    ) {
        buf.vertex(mat, (float) v0.x, (float) v0.y, (float) v0.z).color(r0, g0, b0, a0).endVertex();
        buf.vertex(mat, (float) v1.x, (float) v1.y, (float) v1.z).color(r1, g1, b1, a1).endVertex();
        buf.vertex(mat, (float) v2.x, (float) v2.y, (float) v2.z).color(r2, g2, b2, a2).endVertex();
        buf.vertex(mat, (float) v3.x, (float) v3.y, (float) v3.z).color(r3, g3, b3, a3).endVertex();
    }

    private static Vec3 point(Vec3 O, Vec3 F, Vec3 S, Vec3 N, double f, double s, double n) {
        return new Vec3(
                O.x + F.x * f + S.x * s + N.x * n,
                O.y + F.y * f + S.y * s + N.y * n,
                O.z + F.z * f + S.z * s + N.z * n
        );
    }

    private static final class WorldSlashEffect {
        final int castId;
        final SeveranceGeometry geometry;
        final float propagationSeconds;
        final long startNanos;
        final List<CrossSectionGlowMark> glowMarks = new ArrayList<>();
        boolean hasServerProgress = false;
        double smoothedServerForward;
        int shardsSpawned = 0;

        WorldSlashEffect(int castId, SeveranceGeometry geometry, float propagationSeconds) {
            this.castId = castId;
            this.geometry = geometry;
            this.propagationSeconds = propagationSeconds;
            this.startNanos = System.nanoTime();
            this.smoothedServerForward = geometry.getStartDistance();
        }

        float getElapsedSeconds(long nowNanos) {
            return (float) ((nowNanos - startNanos) * 1.0e-9);
        }

        void onServerProgress(float forwardDist, int[] sampleXYZ) {
            this.hasServerProgress = true;
            this.smoothedServerForward = Math.max(this.smoothedServerForward, forwardDist);
            if (sampleXYZ == null || sampleXYZ.length < 3) return;

            long now = System.nanoTime();
            for (int i = 0; i + 2 < sampleXYZ.length; i += 3) {
                Vec3 center = Vec3.atCenterOf(new BlockPos(sampleXYZ[i], sampleXYZ[i + 1], sampleXYZ[i + 2]));
                if (glowMarks.size() < MAX_GLOW_MARKS_PER_CAST) {
                    glowMarks.add(new CrossSectionGlowMark(center, now, 0.85 + RNG.nextDouble() * 0.70, RNG.nextFloat() * 6.28F));
                }
                for (int k = 0; k < 2 && shardsSpawned < MAX_SHARDS_PER_CAST && ACTIVE_SHARDS.size() < MAX_GLOBAL_SHARDS; k++) {
                    boolean silverDust = RNG.nextFloat() < 0.38F;
                    float cr = silverDust ? 0.85F : (0.36F + RNG.nextFloat() * 0.16F);
                    float cg = silverDust ? 0.92F : (0.34F + RNG.nextFloat() * 0.15F);
                    float cb = silverDust ? 1.00F : (0.32F + RNG.nextFloat() * 0.14F);
                    ACTIVE_SHARDS.add(new DebrisShard(
                            center.x + (RNG.nextDouble() - 0.5) * 1.1,
                            center.y + (RNG.nextDouble() - 0.5) * 1.1,
                            center.z + (RNG.nextDouble() - 0.5) * 1.1,
                            (RNG.nextDouble() - 0.5) * 0.14,
                            0.04 + RNG.nextDouble() * 0.10,
                            (RNG.nextDouble() - 0.5) * 0.14,
                            silverDust ? (0.06F + RNG.nextFloat() * 0.05F) : (0.09F + RNG.nextFloat() * 0.08F),
                            cr, cg, cb,
                            18 + RNG.nextInt(24)
                    ));
                    shardsSpawned++;
                }
            }
        }
    }

    private record CrossSectionGlowMark(Vec3 pos, long spawnNanos, double size, float phase) {}

    private static final class DebrisShard {
        double x, y, z, prevX, prevY, prevZ;
        double vx, vy, vz;
        final float size, r, g, b;
        final int maxAgeTicks;
        int ageTicks = 0;

        DebrisShard(double x, double y, double z, double vx, double vy, double vz,
                    float size, float r, float g, float b, int maxAgeTicks) {
            this.x = this.prevX = x;
            this.y = this.prevY = y;
            this.z = this.prevZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.size = size;
            this.r = r;
            this.g = g;
            this.b = b;
            this.maxAgeTicks = maxAgeTicks;
        }
    }
}
