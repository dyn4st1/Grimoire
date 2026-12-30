package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.SpellTimeline;
import com.grimoire.client.ClientCastingManager;
import com.grimoire.config.ClientConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Fullscreen world-only GLSL post-processing system + graceful 2D fallback (v0.3.0).
 *
 * Oculus + Embeddium + Complementary Reimagined compatibility architecture:
 * - Executes at RenderGuiEvent.Pre (AFTER Oculus finishes its deferred composite/final pass
 *   and writes to mc.getMainRenderTarget(), and BEFORE ALL Minecraft HUD, TomeHud, and trilingual
 *   incantation subtitles are drawn).
 * - Guarantees identical visual fidelity both with Oculus shaders ON and with shaders OFF.
 * - Guarantees HUD & incantation verses are NEVER darkened, desaturated, or displaced.
 * - Maintains ONE reusable TextureTarget resized only when framebuffer dimensions change.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SeverancePostProcessor {
    private static TextureTarget colorCopyTarget;
    private static int cachedWidth = -1;
    private static int cachedHeight = -1;
    private static boolean usedShaderThisFrame = false;

    private SeverancePostProcessor() {}

    public static void releaseGpuResources() {
        if (colorCopyTarget != null) {
            try {
                colorCopyTarget.destroyBuffers();
            } catch (Exception ignored) {
            }
            colorCopyTarget = null;
        }
        cachedWidth = -1;
        cachedHeight = -1;
    }

    private static TextureTarget ensureCopyTarget(int width, int height) {
        if (colorCopyTarget == null) {
            colorCopyTarget = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            colorCopyTarget.setFilterMode(GL11.GL_LINEAR);
            cachedWidth = width;
            cachedHeight = height;
        } else if (cachedWidth != width || cachedHeight != height) {
            colorCopyTarget.resize(width, height, Minecraft.ON_OSX);
            colorCopyTarget.setFilterMode(GL11.GL_LINEAR);
            cachedWidth = width;
            cachedHeight = height;
        }
        return colorCopyTarget;
    }

    @SubscribeEvent
    public static void beforeHud(RenderGuiEvent.Pre event) {
        usedShaderThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        SpellTimeline.Snapshot snap = ClientCastingManager.getCurrentSnapshot();
        if (!snap.requiresPostProcessing()) {
            return;
        }

        if (!ClientConfig.enablePostProcessing() || !ShaderManager.isShaderHealthy()) {
            return;
        }

        ShaderInstance shader = ShaderManager.getWorldSeveranceShader();
        if (shader == null) {
            return;
        }

        RenderTarget mainTarget = mc.getMainRenderTarget();
        int width = mainTarget.width;
        int height = mainTarget.height;
        if (width <= 0 || height <= 0) {
            return;
        }

        boolean pushed = false;
        boolean backedUp = false;
        try {
            TextureTarget copy = ensureCopyTarget(width, height);

            // 1. Copy final composited world color buffer (works identically with Oculus ON or OFF)
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainTarget.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

            // 2. Bind main render target as draw output
            mainTarget.bindWrite(true);

            // 3. Upload all 14 continuous uniforms scaled by client intensity settings
            float intensity = ClientConfig.effectIntensity();
            float sat = Mth.lerp(Mth.clamp(intensity, 0.0F, 1.0F), 1.0F, snap.saturation());
            float bright = 1.0F + (snap.brightness() - 1.0F) * Mth.clamp(intensity, 0.0F, 1.2F);
            float vignette = snap.vignetteStrength() * intensity;
            float slashAngleRad = ClientCastingManager.getActiveVisualAngle().getRadiansF();
            float displacement = ClientConfig.enableScreenDisplacement()
                    ? snap.displacementStrength() * Math.min(1.25F, intensity)
                    : 0.0F;
            float distortion = snap.distortionStrength() * intensity;
            float slashGlow = snap.slashGlow() * Math.max(0.25F, intensity);
            float geomIntensity = snap.geometryIntensity() * Mth.clamp(intensity, 0.25F, 1.25F);

            shader.safeGetUniform("Saturation").set(sat);
            shader.safeGetUniform("Brightness").set(bright);
            shader.safeGetUniform("VignetteStrength").set(vignette);
            shader.safeGetUniform("SlashAngle").set(slashAngleRad);
            shader.safeGetUniform("SlashProgress").set(snap.slashProgress());
            shader.safeGetUniform("SlashWidth").set(snap.slashWidth());
            shader.safeGetUniform("SlashGlow").set(slashGlow);
            shader.safeGetUniform("DisplacementStrength").set(displacement);
            shader.safeGetUniform("DistortionStrength").set(distortion);
            shader.safeGetUniform("ImpactProgress").set(snap.impactProgress());
            shader.safeGetUniform("ChantProgress").set(snap.chantProgress());
            shader.safeGetUniform("GeometryIntensity").set(geomIntensity);
            shader.safeGetUniform("ScreenResolution").set((float) width, (float) height);
            shader.safeGetUniform("Time").set(ClientCastingManager.getContinuousTimeSeconds());

            // 4. Draw fullscreen quad in exact [0..1, 0..1] ortho space
            RenderSystem.backupProjectionMatrix();
            backedUp = true;
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0.0F, 1.0F, 0.0F, 1.0F, -1.0F, 1.0F),
                    VertexSorting.ORTHOGRAPHIC_Z
            );

            PoseStack modelView = RenderSystem.getModelViewStack();
            modelView.pushPose();
            pushed = true;
            modelView.setIdentity();
            RenderSystem.applyModelViewMatrix();

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());

            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder builder = tesselator.getBuilder();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            builder.vertex(0.0, 0.0, 0.0).uv(0.0F, 0.0F).endVertex();
            builder.vertex(1.0, 0.0, 0.0).uv(1.0F, 0.0F).endVertex();
            builder.vertex(1.0, 1.0, 0.0).uv(1.0F, 1.0F).endVertex();
            builder.vertex(0.0, 1.0, 0.0).uv(0.0F, 1.0F).endVertex();
            BufferUploader.drawWithShader(builder.end());

            usedShaderThisFrame = true;
        } catch (RuntimeException t) {
            ShaderManager.markRuntimeFailure(t);
            releaseGpuResources();
        } finally {
            if (pushed) {
                RenderSystem.getModelViewStack().popPose();
                RenderSystem.applyModelViewMatrix();
            }
            if (backedUp) {
                RenderSystem.restoreProjectionMatrix();
            }
            mainTarget.bindWrite(true);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    @SubscribeEvent
    public static void hideReticleDuringCut(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()
                && ClientCastingManager.getCurrentSnapshot().slashProgress() > 0.015F) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderGuiOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        SpellTimeline.Snapshot snap = ClientCastingManager.getCurrentSnapshot();
        GuiGraphics gui = event.getGuiGraphics();
        int guiW = event.getWindow().getGuiScaledWidth();
        int guiH = event.getWindow().getGuiScaledHeight();

        // Graceful 2D fallback (dimming + converging guide rails + silver fissure) if shader disabled/unavailable
        if (!usedShaderThisFrame && snap.requiresPostProcessing()) {
            renderFallback2DOverlay(gui, guiW, guiH, snap);
        }

        // Lightweight geometric sightlines during basic CHANTED spells (Rift Slash, Vital Breath, Frost Ring, Ember Sigil, Thunder Lance) — NO world darkening!
        if (ClientCastingManager.isCastingRiftSlash()) {
            renderRiftSlashChargeLines(gui, guiW, guiH, ClientCastingManager.progress());
        } else if (ClientCastingManager.isCastingBasicChant()) {
            renderBasicChantFocusRing(gui, guiW, guiH, ClientCastingManager.progress(), ClientCastingManager.getActiveSpellId());
        }

        // Bottom-left independent Tome HUD + Hunter Skill Panel + Trilingual Incantation Subtitles
        com.grimoire.client.TomeHud.draw(gui, guiW, guiH, snap);
    }

    /**
     * Renders a clean, understated elemental focus diamond around the crosshair for non-slash basic chants.
     */
    private static void renderBasicChantFocusRing(GuiGraphics gui, int guiW, int guiH, float prog, net.minecraft.resources.ResourceLocation spellId) {
        int rgb = com.grimoire.spell.SpellRegistry.get(spellId)
                .map(s -> s.getAttribute().getColorRgb()).orElse(0xC8DCFF);
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float p = Mth.clamp(prog, 0.0F, 1.0F);
        float cx = guiW * 0.5F;
        float cy = guiH * 0.5F;
        float rad = Mth.lerp(1.0F - (1.0F - p) * (1.0F - p), 22.0F, 8.5F);
        float alpha = Mth.clamp(0.22F + 0.58F * p, 0.0F, 0.80F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f mat = gui.pose().last().pose();

        float invSqrt2 = 0.7071F;
        // Clean converging geometric diamond framing the reticle
        drawLineQuad(mat, cx + rad * 0.5F, cy - rad * 0.5F, invSqrt2, invSqrt2, -invSqrt2, invSqrt2, rad * 0.7F, 0.65F, r, g, b, alpha);
        drawLineQuad(mat, cx + rad * 0.5F, cy + rad * 0.5F, -invSqrt2, invSqrt2, -invSqrt2, -invSqrt2, rad * 0.7F, 0.65F, r, g, b, alpha);
        drawLineQuad(mat, cx - rad * 0.5F, cy + rad * 0.5F, -invSqrt2, -invSqrt2, invSqrt2, -invSqrt2, rad * 0.7F, 0.65F, r, g, b, alpha);
        drawLineQuad(mat, cx - rad * 0.5F, cy - rad * 0.5F, invSqrt2, -invSqrt2, invSqrt2, invSqrt2, rad * 0.7F, 0.65F, r, g, b, alpha);
        RenderSystem.disableBlend();
    }

    /**
     * Renders restrained converging silver-white geometric sightlines during Rift Slash's 1.2s chant.
     * Deliberately light and clean with zero world darkening, visibly distinct from World Severance.
     */
    private static void renderRiftSlashChargeLines(GuiGraphics gui, int guiW, int guiH, float prog) {
        float p = Mth.clamp(prog, 0.0F, 1.0F);
        float theta = ClientCastingManager.getActiveVisualAngle().getRadiansF();
        float dx = (float) Math.cos(theta);
        float dy = (float) -Math.sin(theta);
        float nx = -dy;
        float ny = dx;

        float cx = guiW * 0.5F;
        float cy = guiH * 0.5F;
        float shortSide = Math.min(guiW, guiH);

        float converge = 1.0F - (1.0F - p) * (1.0F - p);
        float offset = Mth.lerp(converge, shortSide * 0.11F, shortSide * 0.012F);
        float halfLen = Mth.lerp(converge, shortSide * 0.06F, shortSide * 0.19F);
        float alpha = Mth.clamp(0.18F + 0.62F * p, 0.0F, 0.80F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f mat = gui.pose().last().pose();

        // Converging silver parallel alignment lines
        drawLineQuad(mat, cx + nx * offset, cy + ny * offset, dx, dy, nx, ny, halfLen, 0.70F, 0.84F, 0.92F, 1.0F, alpha);
        drawLineQuad(mat, cx - nx * offset, cy - ny * offset, dx, dy, nx, ny, halfLen, 0.70F, 0.84F, 0.92F, 1.0F, alpha);

        // Thin bright silver center hairline once nearly ready
        if (p > 0.62F) {
            float coreA = Mth.clamp((p - 0.62F) / 0.38F, 0.0F, 1.0F);
            drawLineQuad(mat, cx, cy, dx, dy, nx, ny, halfLen * 0.95F, 1.6F, 0.70F, 0.84F, 1.0F, coreA * 0.35F);
            drawLineQuad(mat, cx, cy, dx, dy, nx, ny, halfLen * 0.95F, 0.55F, 1.0F, 1.0F, 1.0F, coreA * 0.92F);
        }

        RenderSystem.disableBlend();
    }

    private static void renderFallback2DOverlay(GuiGraphics gui, int guiW, int guiH, SpellTimeline.Snapshot snap) {
        float intensity = ClientConfig.effectIntensity();
        float dimAlpha = Mth.clamp((1.0F - snap.brightness()) * 0.58F * intensity, 0.0F, 0.48F);
        if (dimAlpha > 0.01F) {
            int argb = ((int) (dimAlpha * 255.0F) << 24) | 0x090D16;
            gui.fill(0, 0, guiW, guiH, argb);
        }

        float theta = ClientCastingManager.getActiveVisualAngle().getRadiansF();
        float dx = (float) Math.cos(theta);
        float dy = (float) -Math.sin(theta); // GUI +Y points down
        float nx = -dy;
        float ny = dx;

        float cx = guiW * 0.5F;
        float cy = guiH * 0.5F;
        float shortSide = Math.min(guiW, guiH);
        float edgeX = Math.abs(dx) > 1e-4F ? (cx / Math.abs(dx)) : 1e6F;
        float edgeY = Math.abs(dy) > 1e-4F ? (cy / Math.abs(dy)) : 1e6F;
        float edgeDist = Math.min(edgeX, edgeY);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f mat = gui.pose().last().pose();

        // Subtle converging geometric guide rails in fallback mode
        if (snap.geometryIntensity() > 0.05F && snap.impactProgress() < 0.15F) {
            float lock = Mth.clamp((snap.chantProgress() - 0.30F) / 0.70F, 0.0F, 1.0F);
            float offset = Mth.lerp(lock, shortSide * 0.14F, shortSide * 0.010F);
            float railHalfLen = Mth.lerp(lock, shortSide * 0.22F, edgeDist * 0.65F);
            float gAlpha = snap.geometryIntensity() * (1.0F - Mth.clamp((snap.slashProgress() - 0.32F) / 0.25F, 0.0F, 1.0F)) * 0.45F;
            if (gAlpha > 0.01F) {
                drawLineQuad(mat, cx + nx * offset, cy + ny * offset, dx, dy, nx, ny, railHalfLen, 0.6F, 0.78F, 0.90F, 1.0F, gAlpha);
                drawLineQuad(mat, cx - nx * offset, cy - ny * offset, dx, dy, nx, ny, railHalfLen, 0.6F, 0.78F, 0.90F, 1.0F, gAlpha);
            }
        }

        if (snap.slashProgress() > 0.005F) {
            float halfLen = edgeDist * snap.slashProgress();
            float coreHalfW = Math.max(0.75F, snap.slashWidth() * shortSide * 0.70F);
            float glowHalfW = coreHalfW * 4.5F;
            float alpha = Mth.clamp((1.0F - snap.impactProgress() * 0.85F) * (0.45F + snap.slashGlow() * 0.55F), 0.0F, 1.0F);
            drawLineQuad(mat, cx, cy, dx, dy, nx, ny, halfLen, glowHalfW, 0.68F, 0.85F, 1.0F, alpha * 0.42F);
            drawLineQuad(mat, cx, cy, dx, dy, nx, ny, halfLen, coreHalfW, 1.0F, 1.0F, 1.0F, alpha);
        }

        RenderSystem.disableBlend();
    }

    private static void drawLineQuad(
            Matrix4f mat,
            float cx, float cy,
            float dx, float dy,
            float nx, float ny,
            float halfLen, float halfW,
            float r, float g, float b, float a
    ) {
        float x0 = cx - dx * halfLen;
        float y0 = cy - dy * halfLen;
        float x1 = cx + dx * halfLen;
        float y1 = cy + dy * halfLen;

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buf.vertex(mat, x0 - nx * halfW, y0 - ny * halfW, 0.0F).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1 - nx * halfW, y1 - ny * halfW, 0.0F).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1 + nx * halfW, y1 + ny * halfW, 0.0F).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0 + nx * halfW, y0 + ny * halfW, 0.0F).color(r, g, b, a).endVertex();
        BufferUploader.drawWithShader(buf.end());
    }
}
