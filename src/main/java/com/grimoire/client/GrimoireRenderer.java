package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.SpellTimeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Original 3D procedural renderer (BEWLR) for Ancient Grimoire (grimoire:ancient_grimoire).
 *
 * Uses custom 256x256 leather/silver/parchment atlas (ancient_grimoire_atlas.png) and matching
 * emissive rune overlay (ancient_grimoire_glow.png) to render:
 * - Heavy ribbed leather spine with silver bands
 * - Hinged front and back leather covers with riveted silver clasps & dark-gold geometric crest
 * - Thick layered yellowed parchment page blocks
 * - Animated turning parchment leaf sweeping right-to-left during Phase A/B
 * - Progressive left-to-right glowing silver-white runic lines across the open pages
 * - Subtle levitation and micro-tremble at READY
 */
public final class GrimoireRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation ATLAS_TEX =
            GrimoireMod.id("textures/item/ancient_grimoire_atlas.png");
    private static final ResourceLocation GLOW_TEX =
            GrimoireMod.id("textures/item/ancient_grimoire_glow.png");

    // Physical book dimensions (in model space units, ~1 block = 1.0)
    private static final float COVER_W = 0.40F;
    private static final float COVER_H = 0.54F;
    private static final float COVER_T = 0.026F;
    private static final float SPINE_W = 0.14F;
    private static final float PAGE_W = 0.365F;
    private static final float PAGE_H = 0.495F;
    private static final float PAGE_T = 0.048F;

    public GrimoireRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        SpellTimeline.Snapshot snap = ClientCastingManager.getCurrentSnapshot();
        float open = 0.0F;
        float pageTurn = 0.0F;
        float runeGlow = 0.10F; // faint ambient silver glint on front cover crest
        float hoverAmp = 0.0F;
        float[] lineReveal = new float[]{0, 0, 0, 0};

        boolean isHandView = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;

        if (isHandView && (snap.bookOpen() > 0.001F || snap.runeGlow() > 0.001F)) {
            open = snap.bookOpen();
            pageTurn = snap.pageTurnProgress();
            runeGlow = Math.max(0.10F, snap.runeGlow());
            hoverAmp = snap.bookHoverAmp();
            lineReveal = snap.lineReveal();
        }

        poseStack.pushPose();
        // Center item pivot
        poseStack.translate(0.5F, 0.5F, 0.5F);
        applyDisplayContextTransform(poseStack, context, open);

        renderGrimoireGeometry(
                poseStack,
                bufferSource,
                packedLight,
                packedOverlay,
                open,
                pageTurn,
                runeGlow,
                hoverAmp,
                lineReveal,
                ClientCastingManager.getContinuousTimeSeconds()
        );
        poseStack.popPose();
    }

    /**
     * Direct entry point used by CastingAnimationHandler for bespoke first-person choreography.
     */
    public void renderAnimatedBook(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            SpellTimeline.Snapshot snap,
            float timeSeconds
    ) {
        renderGrimoireGeometry(
                poseStack,
                bufferSource,
                packedLight,
                packedOverlay,
                snap.bookOpen(),
                snap.pageTurnProgress(),
                Math.max(0.10F, snap.runeGlow()),
                snap.bookHoverAmp(),
                snap.lineReveal(),
                timeSeconds
        );
    }

    private static void applyDisplayContextTransform(PoseStack poseStack, ItemDisplayContext context, float open) {
        switch (context) {
            case GUI -> {
                // Present closed tome heroically angled so leather cover, silver clasps, gold crest & thick pages pop!
                poseStack.translate(-0.04F, -0.02F, 0.0F);
                poseStack.scale(1.32F, 1.32F, 1.32F);
                poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(-32.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-12.0F));
            }
            case GROUND -> {
                poseStack.scale(0.85F, 0.85F, 0.85F);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
            case FIXED -> {
                poseStack.scale(1.15F, 1.15F, 1.15F);
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                poseStack.translate(0.0F, 0.05F, -0.05F);
                poseStack.scale(0.90F, 0.90F, 0.90F);
                if (open > 0.05F) {
                    // Open outward in front of third-person caster
                    poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(open, 78.0F, 48.0F)));
                    poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(open, -15.0F, 0.0F)));
                } else {
                    poseStack.mulPose(Axis.XP.rotationDegrees(78.0F));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND ? -14.0F : 14.0F));
                }
            }
            case FIRST_PERSON_RIGHT_HAND -> {
                // Idle closed hold in right hand (active casting is handled smoothly by CastingAnimationHandler)
                poseStack.translate(0.02F, -0.05F, -0.04F);
                poseStack.scale(0.95F, 0.95F, 0.95F);
                poseStack.mulPose(Axis.YP.rotationDegrees(-115.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(8.0F));
            }
            case FIRST_PERSON_LEFT_HAND -> {
                poseStack.translate(-0.02F, -0.05F, -0.04F);
                poseStack.scale(0.95F, 0.95F, 0.95F);
                poseStack.mulPose(Axis.YP.rotationDegrees(115.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-8.0F));
            }
            default -> {
            }
        }
    }

    private void renderGrimoireGeometry(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay,
            float open,
            float pageTurn,
            float runeGlow,
            float hoverAmp,
            float[] lineReveal,
            float timeSeconds
    ) {
        poseStack.pushPose();

        // Subtle levitation & high-frequency micro-tremble at READY
        if (hoverAmp > 0.005F) {
            float floatY = (float) Math.sin(timeSeconds * 4.2F) * 0.014F * hoverAmp;
            float tremX = (float) Math.sin(timeSeconds * 47.0F) * 0.0022F * hoverAmp;
            float tremY = (float) Math.cos(timeSeconds * 53.0F) * 0.0018F * hoverAmp;
            poseStack.translate(tremX, floatY + tremY, 0.0F);
        }

        // Open angle: 0.0 (closed: covers parallel at ±88 deg around spine) -> 1.0 (open flat at ±16 deg V-cradle)
        float wingAngleDeg = Mth.lerp(open, 88.0F, 17.0F);
        float halfSpine = SPINE_W * 0.5F;

        VertexConsumer baseVc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ATLAS_TEX));

        // 1. Heavy Ribbed Spine (centered along X=0, height Y in [-COVER_H/2..+COVER_H/2], depth Z in [-COVER_T..0])
        drawBox(
                poseStack, baseVc, packedLight, packedOverlay,
                -halfSpine, -COVER_H * 0.5F, -COVER_T,
                halfSpine, COVER_H * 0.5F, 0.006F,
                192 / 256F, 0F, 232 / 256F, 128 / 256F, // spine UV
                192 / 256F, 128 / 256F, 256 / 256F, 256 / 256F // lining UV
        );

        // 2. Left Wing (Front Cover when closed -> opens to player's left)
        poseStack.pushPose();
        poseStack.translate(-halfSpine, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-wingAngleDeg));

        // Left dark leather cover (extends toward -X)
        drawCoverBox(
                poseStack, baseVc, packedLight, packedOverlay,
                -COVER_W, -COVER_H * 0.5F, -COVER_T,
                0.0F, COVER_H * 0.5F, 0.0F,
                0 / 256F, 0F, 96 / 256F, 128 / 256F // Front cover UV with silver clasps & World Severance crest!
        );

        // Left thick parchment page block (sits inside front cover, Z in [0..PAGE_T])
        drawPageBlock(
                poseStack, baseVc, packedLight, packedOverlay,
                -PAGE_W, -PAGE_H * 0.5F, 0.001F,
                -0.006F, PAGE_H * 0.5F, PAGE_T,
                0 / 256F, 128 / 256F, 96 / 256F, 256 / 256F // Left open parchment page UV
        );

        // Emissive front cover crest + progressive left-page silver runes!
        if (runeGlow > 0.02F) {
            VertexConsumer glowVc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
            // Subtle front cover crest glow (facing -Z exterior)
            drawTexturedQuad(
                    poseStack, glowVc, LightTexture.FULL_BRIGHT, packedOverlay,
                    0.0F, -COVER_H * 0.5F, -COVER_T - 0.0015F,
                    -COVER_W, -COVER_H * 0.5F, -COVER_T - 0.0015F,
                    -COVER_W, COVER_H * 0.5F, -COVER_T - 0.0015F,
                    0.0F, COVER_H * 0.5F, -COVER_T - 0.0015F,
                    0 / 256F, 128 / 256F, 96 / 256F, 0F,
                    0, 0, -1, 1.0F, 1.0F, 1.0F, Mth.clamp(runeGlow * 0.85F, 0.0F, 1.0F)
            );
            // Left page illuminated arcane diagram + lines 1 & 2 lighting up left-to-right!
            if (open > 0.15F) {
                drawProgressivePageGlow(poseStack, glowVc, packedOverlay,
                        -PAGE_W, -0.006F, -PAGE_H * 0.5F, PAGE_H * 0.5F, PAGE_T + 0.0022F,
                        0 / 256F, 96 / 256F, runeGlow, lineReveal[0], lineReveal[1], true);
            }
        }
        poseStack.popPose();

        baseVc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ATLAS_TEX));
        // 3. Right Wing (Back Cover -> opens to player's right)
        poseStack.pushPose();
        poseStack.translate(halfSpine, 0.0F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(wingAngleDeg));

        // Right dark leather back cover (extends toward +X)
        drawCoverBox(
                poseStack, baseVc, packedLight, packedOverlay,
                0.0F, -COVER_H * 0.5F, -COVER_T,
                COVER_W, COVER_H * 0.5F, 0.0F,
                96 / 256F, 0F, 192 / 256F, 128 / 256F // Back cover UV
        );

        // Right thick parchment page block
        drawPageBlock(
                poseStack, baseVc, packedLight, packedOverlay,
                0.006F, -PAGE_H * 0.5F, 0.001F,
                PAGE_W, PAGE_H * 0.5F, PAGE_T,
                96 / 256F, 128 / 256F, 192 / 256F, 256 / 256F // Right open parchment page UV
        );

        // Emissive right page runes (lines 3 & 4 illuminating left-to-right!)
        if (runeGlow > 0.02F && open > 0.15F) {
            VertexConsumer glowVc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
            drawProgressivePageGlow(poseStack, glowVc, packedOverlay,
                    0.006F, PAGE_W, -PAGE_H * 0.5F, PAGE_H * 0.5F, PAGE_T + 0.0022F,
                    96 / 256F, 192 / 256F, runeGlow, lineReveal[2], lineReveal[3], false);
        }
        poseStack.popPose();

        // 4. Animated Turning Parchment Page Leaf (sweeps smoothly from right block to left block!)
        if (open > 0.25F && pageTurn > 0.005F && pageTurn < 0.995F) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, PAGE_T + 0.005F);
            // Sweep from right (+wingAngle) across center (+90) to left (180 - wingAngle)
            float leafAngleDeg = Mth.lerp(pageTurn, wingAngleDeg, 180.0F - wingAngleDeg);
            // Slight arch lift mid-turn for tactile curved parchment motion
            float archLift = (float) Math.sin(pageTurn * Math.PI) * 0.032F;
            poseStack.translate(0.0F, 0.0F, archLift);
            poseStack.mulPose(Axis.YP.rotationDegrees(leafAngleDeg));

            baseVc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(ATLAS_TEX));
            // Front & back face of thin turning sheet
            drawTexturedQuad(
                    poseStack, baseVc, packedLight, packedOverlay,
                    0.005F, -PAGE_H * 0.49F, 0.0F,
                    PAGE_W * 0.98F, -PAGE_H * 0.49F, 0.0F,
                    PAGE_W * 0.98F, PAGE_H * 0.49F, 0.0F,
                    0.005F, PAGE_H * 0.49F, 0.0F,
                    96 / 256F, 256 / 256F, 192 / 256F, 128 / 256F,
                    0, 0, 1, 1.0F, 1.0F, 1.0F, 1.0F
            );
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    /**
     * Renders the silver-white glowing diagram and progressive left-to-right glowing script rows on an open page.
     */
    private static void drawProgressivePageGlow(
            PoseStack poseStack,
            VertexConsumer vc,
            int overlay,
            float xMin, float xMax,
            float yMin, float yMax,
            float z,
            float uMin, float uMax,
            float runeGlow,
            float revealTopHalf,
            float revealBottomHalf,
            boolean isLeftPage
    ) {
        float yMid = Mth.lerp(0.50F, yMin, yMax);
        float yLineSplit = Mth.lerp(0.25F, yMin, yMax);
        float vTop = 128.0F / 256.0F;
        float vMid = 192.0F / 256.0F;
        float vSplit = 224.0F / 256.0F;
        float vBottom = 256.0F / 256.0F;

        // Top half: arcane geometric spatial diagram glows steadily with runeGlow
        float diagramAlpha = Mth.clamp(runeGlow * 0.92F, 0.0F, 1.0F);
        drawTexturedQuad(
                poseStack, vc, LightTexture.FULL_BRIGHT, overlay,
                xMin, yMid, z, xMax, yMid, z, xMax, yMax, z, xMin, yMax, z,
                uMin, vMid, uMax, vTop,
                0, 0, 1, 0.92F, 0.96F, 1.0F, diagramAlpha
        );

        // Upper script lines: clip smoothly left-to-right using revealTopHalf
        float r1 = Mth.clamp(Math.max(runeGlow * 0.22F, revealTopHalf), 0.0F, 1.0F);
        if (r1 > 0.01F) {
            float xCut1 = Mth.lerp(r1, xMin, xMax);
            float uCut1 = Mth.lerp(r1, uMin, uMax);
            float a1 = Mth.clamp(0.25F + runeGlow * 0.75F, 0.0F, 1.0F);
            drawTexturedQuad(
                    poseStack, vc, LightTexture.FULL_BRIGHT, overlay,
                    xMin, yLineSplit, z, xCut1, yLineSplit, z, xCut1, yMid, z, xMin, yMid, z,
                    uMin, vSplit, uCut1, vMid,
                    0, 0, 1, 0.95F, 0.98F, 1.0F, a1
            );
        }

        // Lower script lines: clip smoothly left-to-right using revealBottomHalf
        float r2 = Mth.clamp(Math.max(runeGlow * 0.18F, revealBottomHalf), 0.0F, 1.0F);
        if (r2 > 0.01F) {
            float xCut2 = Mth.lerp(r2, xMin, xMax);
            float uCut2 = Mth.lerp(r2, uMin, uMax);
            float a2 = Mth.clamp(0.25F + runeGlow * 0.75F, 0.0F, 1.0F);
            drawTexturedQuad(
                    poseStack, vc, LightTexture.FULL_BRIGHT, overlay,
                    xMin, yMin, z, xCut2, yMin, z, xCut2, yLineSplit, z, xMin, yLineSplit, z,
                    uMin, vBottom, uCut2, vSplit,
                    0, 0, 1, 0.95F, 0.98F, 1.0F, a2
            );
        }
    }

    private static void drawCoverBox(
            PoseStack poseStack, VertexConsumer vc, int light, int overlay,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float u0, float v0, float u1, float v1
    ) {
        // Exterior leather cover (-Z face)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                u0, v1, u1, v0, 0, 0, -1, 1, 1, 1, 1);
        // Interior burgundy velvet lining (+Z face)
        float lu0 = 192 / 256F, lv0 = 128 / 256F, lu1 = 256 / 256F, lv1 = 256 / 256F;
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                lu0, lv1, lu1, lv0, 0, 0, 1, 1, 1, 1, 1);
        // Thick cover edges (dark leather trim)
        drawEdges(poseStack, vc, light, overlay, x0, y0, z0, x1, y1, z1, 196 / 256F, 4 / 256F, 224 / 256F, 124 / 256F);
    }

    private static void drawPageBlock(
            PoseStack poseStack, VertexConsumer vc, int light, int overlay,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float pageU0, float pageV0, float pageU1, float pageV1
    ) {
        // Open readable parchment top surface (+Z face)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                pageU0, pageV1, pageU1, pageV0, 0, 0, 1, 1, 1, 1, 1);
        // Back face against cover (-Z)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                232 / 256F, 128 / 256F, 256 / 256F, 0F, 0, 0, -1, 1, 1, 1, 1);
        // Layered individual parchment sheet edges on all 4 sides
        drawEdges(poseStack, vc, light, overlay, x0, y0, z0, x1, y1, z1, 232 / 256F, 0F, 256 / 256F, 128 / 256F);
    }

    private static void drawBox(
            PoseStack poseStack, VertexConsumer vc, int light, int overlay,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float u0, float v0, float u1, float v1,
            float inU0, float inV0, float inU1, float inV1
    ) {
        // Back exterior (-Z)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                u0, v1, u1, v0, 0, 0, -1, 1, 1, 1, 1);
        // Inner spine (+Z)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                inU0, inV1, inU1, inV0, 0, 0, 1, 1, 1, 1, 1);
        drawEdges(poseStack, vc, light, overlay, x0, y0, z0, x1, y1, z1, u0, v0, u1, v1);
    }

    private static void drawEdges(
            PoseStack poseStack, VertexConsumer vc, int light, int overlay,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float u0, float v0, float u1, float v1
    ) {
        // Top (+Y)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
                u0, v1, u1, v0, 0, 1, 0, 0.95F, 0.95F, 0.95F, 1);
        // Bottom (-Y)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
                u0, v1, u1, v0, 0, -1, 0, 0.85F, 0.85F, 0.85F, 1);
        // Left (-X)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
                u0, v1, u1, v0, -1, 0, 0, 0.90F, 0.90F, 0.90F, 1);
        // Right (+X)
        drawTexturedQuad(poseStack, vc, light, overlay,
                x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
                u0, v1, u1, v0, 1, 0, 0, 0.90F, 0.90F, 0.90F, 1);
    }

    private static void drawTexturedQuad(
            PoseStack poseStack, VertexConsumer vc, int light, int overlay,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz,
            float r, float g, float b, float a
    ) {
        PoseStack.Pose last = poseStack.last();
        Matrix4f pose = last.pose();
        Matrix3f normal = last.normal();

        vc.vertex(pose, x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        vc.vertex(pose, x1, y1, z1).color(r, g, b, a).uv(u1, v0).overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        vc.vertex(pose, x2, y2, z2).color(r, g, b, a).uv(u1, v1).overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        vc.vertex(pose, x3, y3, z3).color(r, g, b, a).uv(u0, v1).overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
    }
}
