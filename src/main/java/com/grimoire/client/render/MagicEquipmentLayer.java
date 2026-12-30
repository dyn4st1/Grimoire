package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.client.ClientCastingManager;
import com.grimoire.client.ClientEquipmentCache;
import com.grimoire.client.ClientHunterData;
import com.grimoire.equipment.AppearanceMode;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.equipment.MagicEquipmentItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Custom PlayerRenderer layer rendering Grimoire's independent 3D Magic Equipment models
 * and Phase Shift spatial aura rings (v0.5.0).
 *
 * Strict rendering rules:
 * - Only renders 3D Magic Equipment when {@link AppearanceMode#MAGIC} is selected.
 * - Deterministic render order: Chest FullArmor / Cloak -> Head Crown -> Phase Shift geometric aura.
 * - Boots use {@code ModelStyle.NONE} (no bulky foot geometry).
 * - Compatible with Oculus + Embeddium + Complementary Reimagined (uses standard RenderTypes).
 */
public class MagicEquipmentLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEX_EMBER_CROWN =
            GrimoireMod.id("textures/equipment/ember_crown.png");
    private static final ResourceLocation TEX_RIFT_CLOAK =
            GrimoireMod.id("textures/equipment/rift_cloak.png");
    private static final ResourceLocation TEX_VOIDPHASE_CLOAK =
            GrimoireMod.id("textures/equipment/voidphase_cloak.png");
    private static final ResourceLocation TEX_STONEHEART_ARMOR =
            GrimoireMod.id("textures/equipment/stoneheart_armor.png");
    private static final ResourceLocation TEX_HEAVY_CRYSTAL_ARMOR =
            GrimoireMod.id("textures/equipment/heavy_crystal_chestplate.png");

    private final MagicEquipmentModels.CrownModel crownModel;
    private final MagicEquipmentModels.CloakModel cloakModel;
    private final MagicEquipmentModels.FullArmorModel fullArmorModel;

    public MagicEquipmentLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
            EntityModelSet modelSet
    ) {
        super(parent);
        this.crownModel = new MagicEquipmentModels.CrownModel(modelSet.bakeLayer(MagicEquipmentModels.CROWN_LAYER));
        this.cloakModel = new MagicEquipmentModels.CloakModel(modelSet.bakeLayer(MagicEquipmentModels.CLOAK_LAYER));
        this.fullArmorModel = new MagicEquipmentModels.FullArmorModel(modelSet.bakeLayer(MagicEquipmentModels.FULL_ARMOR_LAYER));
    }

    @Override
    public void render(
            @NotNull PoseStack poseStack,
            @NotNull MultiBufferSource buffer,
            int packedLight,
            @NotNull AbstractClientPlayer player,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (player.isInvisible() || player.isSpectator()) return;

        ResolvedVisual vis = resolveVisualState(player);
        boolean phaseShifted = vis.phaseShifted();
        float alpha = phaseShifted ? 0.42F : 1.0F;
        float rTint = phaseShifted ? 0.78F : 1.0F;
        float gTint = phaseShifted ? 0.85F : 1.0F;
        float bTint = phaseShifted ? 1.00F : 1.0F;

        // 1. Render 3D Magic Equipment ONLY in MAGIC appearance mode!
        if (vis.mode() == AppearanceMode.MAGIC) {
            boolean isCasting = (Minecraft.getInstance().player == player) && ClientCastingManager.isCasting();

            // Layer 1: Chest slot (Full Armor OR Flowing Cloak — mutually exclusive, zero overlap!)
            ItemStack chest = vis.chest();
            if (chest.getItem() instanceof MagicEquipmentItem gear) {
                MagicEquipmentItem.ModelStyle style = gear.getModelStyle();
                if (style == MagicEquipmentItem.ModelStyle.FULL_ARMOR_E || style == MagicEquipmentItem.ModelStyle.FULL_ARMOR_D) {
                    ResourceLocation tex = (style == MagicEquipmentItem.ModelStyle.FULL_ARMOR_D)
                            ? TEX_HEAVY_CRYSTAL_ARMOR : TEX_STONEHEART_ARMOR;
                    RenderType rt = phaseShifted ? RenderType.entityTranslucent(tex) : RenderType.entityCutoutNoCull(tex);
                    VertexConsumer vc = buffer.getBuffer(rt);
                    fullArmorModel.render(getParentModel(), poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY,
                            rTint, gTint, bTint, alpha);
                } else if (style == MagicEquipmentItem.ModelStyle.CLOAK_E || style == MagicEquipmentItem.ModelStyle.CLOAK_D) {
                    ResourceLocation tex = (style == MagicEquipmentItem.ModelStyle.CLOAK_D)
                            ? TEX_VOIDPHASE_CLOAK : TEX_RIFT_CLOAK;
                    RenderType rt = phaseShifted ? RenderType.entityTranslucent(tex) : RenderType.entityCutoutNoCull(tex);
                    VertexConsumer vc = buffer.getBuffer(rt);
                    cloakModel.render(player, getParentModel(), partialTick, isCasting,
                            poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY,
                            rTint, gTint, bTint, alpha);
                }
            }

            // Layer 2: Head slot (Sculpted Crown / Circlet — cleanly offset outside head mesh)
            ItemStack head = vis.head();
            if (head.getItem() instanceof MagicEquipmentItem gear
                    && gear.getModelStyle() == MagicEquipmentItem.ModelStyle.CROWN) {
                RenderType rt = phaseShifted ? RenderType.entityTranslucent(TEX_EMBER_CROWN)
                        : RenderType.entityCutoutNoCull(TEX_EMBER_CROWN);
                VertexConsumer vc = buffer.getBuffer(rt);
                crownModel.render(getParentModel(), poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY,
                        rTint, gTint, bTint, alpha);
            }
        }

        // 2. Render Phase Shift translucent spatial body shimmer + geometric rings
        if (phaseShifted) {
            renderPhaseShiftVisuals(player, poseStack, buffer, packedLight, ageInTicks);
        }
    }

    private void renderPhaseShiftVisuals(
            AbstractClientPlayer player, PoseStack poseStack, MultiBufferSource buffer, int packedLight, float ageInTicks
    ) {
        // Subtle expanded translucent spatial silhouette shimmer (100% Oculus-safe!)
        poseStack.pushPose();
        poseStack.scale(1.045F, 1.02F, 1.045F);
        VertexConsumer ghost = buffer.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation()));
        getParentModel().renderToBuffer(poseStack, ghost, packedLight, OverlayTexture.NO_OVERLAY,
                0.70F, 0.82F, 1.00F, 0.34F);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.55F, 0.0F);
        VertexConsumer lines = buffer.getBuffer(RenderType.lines());

        // Two counter-rotating slender silver-violet spatial geometry rings
        for (int ring = 0; ring < 2; ring++) {
            poseStack.pushPose();
            float tiltX = (ring == 0 ? 22.0F : -28.0F) + Mth.sin(ageInTicks * 0.12F + ring) * 8.0F;
            float spinY = ageInTicks * (ring == 0 ? 5.5F : -4.2F);
            poseStack.mulPose(Axis.XP.rotationDegrees(tiltX));
            poseStack.mulPose(Axis.YP.rotationDegrees(spinY));

            float radius = ring == 0 ? 0.62F : 0.72F;
            Matrix4f mat = poseStack.last().pose();
            Matrix3f norm = poseStack.last().normal();
            int segs = 24;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                float x0 = Mth.cos(a0) * radius;
                float z0 = Mth.sin(a0) * radius;
                float x1 = Mth.cos(a1) * radius;
                float z1 = Mth.sin(a1) * radius;
                float cr = ring == 0 ? 0.85F : 0.62F;
                float cg = ring == 0 ? 0.92F : 0.72F;
                float cb = 1.00F;
                lines.vertex(mat, x0, 0.0F, z0).color(cr, cg, cb, 0.88F).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
                lines.vertex(mat, x1, 0.0F, z1).color(cr, cg, cb, 0.88F).normal(norm, 0.0F, 1.0F, 0.0F).endVertex();
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    public record ResolvedVisual(AppearanceMode mode, boolean phaseShifted, ItemStack head, ItemStack chest) {}

    public static ResolvedVisual resolveVisualState(AbstractClientPlayer player) {
        ClientEquipmentCache.PlayerVisualState cached = ClientEquipmentCache.get(player.getId());
        if (cached != null) {
            return new ResolvedVisual(
                    cached.appearanceMode(),
                    cached.phaseShifted(),
                    cached.getStack(MagicEquipSlot.HEAD),
                    cached.getStack(MagicEquipSlot.CHEST)
            );
        }
        if (Minecraft.getInstance().player == player) {
            var profile = ClientHunterData.getProfile();
            var eq = profile.getEquipment();
            return new ResolvedVisual(
                    eq.getAppearanceMode(),
                    profile.getPhaseShiftRemainingTicks() > 0,
                    eq.getStack(MagicEquipSlot.HEAD),
                    eq.getStack(MagicEquipSlot.CHEST)
            );
        }
        return new ResolvedVisual(AppearanceMode.MAGIC, false, ItemStack.EMPTY, ItemStack.EMPTY);
    }
}
