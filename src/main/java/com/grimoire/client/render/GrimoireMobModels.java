package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.entity.EmberSentinelEntity;
import com.grimoire.entity.FrostCrystalHoundEntity;
import com.grimoire.entity.GrimoireDungeonMob;
import com.grimoire.entity.RockCrystalConstructEntity;
import com.grimoire.entity.ThunderWraithEntity;
import com.grimoire.entity.WitheredTreantEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * Original 3D EntityModels for all 5 E-rank Fallen Realm dungeon monsters (v0.5.0).
 * Each mob has a distinct non-vanilla silhouette and telegraph attack animation driven by
 * {@link GrimoireDungeonMob#getTelegraphTicks()}.
 */
public final class GrimoireMobModels {
    public static final ModelLayerLocation WITHERED_TREANT_LAYER =
            new ModelLayerLocation(GrimoireMod.id("withered_treant"), "main");
    public static final ModelLayerLocation ROCK_CRYSTAL_CONSTRUCT_LAYER =
            new ModelLayerLocation(GrimoireMod.id("rock_crystal_construct"), "main");
    public static final ModelLayerLocation FROST_CRYSTAL_HOUND_LAYER =
            new ModelLayerLocation(GrimoireMod.id("frost_crystal_hound"), "main");
    public static final ModelLayerLocation EMBER_SENTINEL_LAYER =
            new ModelLayerLocation(GrimoireMod.id("ember_sentinel"), "main");
    public static final ModelLayerLocation THUNDER_WRAITH_LAYER =
            new ModelLayerLocation(GrimoireMod.id("thunder_wraith"), "main");

    private GrimoireMobModels() {}

    // =========================================================================
    // 1. Withered Treant (枯界树灵) — Tall gnarled bark silhouette with antlers
    // =========================================================================
    public static class WitheredTreantModel extends EntityModel<WitheredTreantEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart body;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        public WitheredTreantModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.body = root.getChild("body");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            PartDefinition head = part.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8),
                    PartPose.offset(0.0F, -8.0F, 0.0F));
            // Branching antler crown
            head.addOrReplaceChild("antler_l",
                    CubeListBuilder.create().texOffs(32, 0).addBox(2.0F, -15.0F, -1.0F, 2, 8, 2)
                            .texOffs(40, 0).addBox(3.5F, -17.0F, -1.0F, 2, 4, 2),
                    PartPose.rotation(0.0F, 0.0F, 0.25F));
            head.addOrReplaceChild("antler_r",
                    CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -15.0F, -1.0F, 2, 8, 2)
                            .texOffs(40, 0).addBox(-5.5F, -17.0F, -1.0F, 2, 4, 2),
                    PartPose.rotation(0.0F, 0.0F, -0.25F));

            // Tall twisted bark torso + glowing emerald heart
            PartDefinition body = part.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 16).addBox(-5.0F, 0.0F, -3.5F, 10, 17, 7)
                            .texOffs(34, 16).addBox(-2.5F, 4.0F, -4.0F, 5, 5, 1),
                    PartPose.offset(0.0F, -8.0F, 0.0F));
            body.addOrReplaceChild("bark_shoulder_l",
                    CubeListBuilder.create().texOffs(34, 24).addBox(4.5F, -2.0F, -3.0F, 3, 6, 6),
                    PartPose.ZERO);
            body.addOrReplaceChild("bark_shoulder_r",
                    CubeListBuilder.create().texOffs(34, 24).addBox(-7.5F, -2.0F, -3.0F, 3, 6, 6),
                    PartPose.ZERO);

            part.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(0, 40).addBox(-3.5F, -1.0F, -2.0F, 4, 18, 4),
                    PartPose.offset(-6.5F, -6.0F, 0.0F));
            part.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(16, 40).addBox(-0.5F, -1.0F, -2.0F, 4, 18, 4),
                    PartPose.offset(6.5F, -6.0F, 0.0F));

            part.addOrReplaceChild("right_leg",
                    CubeListBuilder.create().texOffs(36, 40).addBox(-2.5F, 0.0F, -2.5F, 5, 15, 5),
                    PartPose.offset(-2.8F, 9.0F, 0.0F));
            part.addOrReplaceChild("left_leg",
                    CubeListBuilder.create().texOffs(36, 40).addBox(-2.5F, 0.0F, -2.5F, 5, 15, 5),
                    PartPose.offset(2.8F, 9.0F, 0.0F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull WitheredTreantEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            this.head.xRot = headPitch * Mth.DEG_TO_RAD;
            this.rightLeg.xRot = Mth.cos(limbSwing * 0.6F) * 0.7F * limbSwingAmount;
            this.leftLeg.xRot = Mth.cos(limbSwing * 0.6F + Mth.PI) * 0.7F * limbSwingAmount;

            if (entity.getTelegraphTicks() > 0) {
                float pulse = Mth.sin(ageInTicks * 0.6F) * 0.15F;
                this.rightArm.xRot = -2.25F + pulse;
                this.leftArm.xRot = -2.25F - pulse;
                this.rightArm.zRot = 0.35F;
                this.leftArm.zRot = -0.35F;
            } else {
                this.rightArm.xRot = Mth.cos(limbSwing * 0.6F + Mth.PI) * 0.65F * limbSwingAmount - 0.15F;
                this.leftArm.xRot = Mth.cos(limbSwing * 0.6F) * 0.65F * limbSwingAmount - 0.15F;
                this.rightArm.zRot = 0.08F + Mth.sin(ageInTicks * 0.08F) * 0.04F;
                this.leftArm.zRot = -0.08F - Mth.sin(ageInTicks * 0.08F) * 0.04F;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack pose, @NotNull VertexConsumer vc, int light, int overlay,
                                   float r, float g, float b, float a) {
            root.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 2. Rock Crystal Construct (岩晶造物) — Broad monolith golem with crystal spires
    // =========================================================================
    public static class RockCrystalConstructModel extends EntityModel<RockCrystalConstructEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        public RockCrystalConstructModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            part.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -6.5F, -4.5F, 9, 7, 9),
                    PartPose.offset(0.0F, -2.0F, -1.0F));

            PartDefinition body = part.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 16).addBox(-7.5F, 0.0F, -5.0F, 15, 13, 10)
                            .texOffs(0, 39).addBox(-5.0F, 13.0F, -3.5F, 10, 4, 7),
                    PartPose.offset(0.0F, -2.0F, 0.0F));
            // Jutting amber-crystal shoulder spires
            body.addOrReplaceChild("spire_l",
                    CubeListBuilder.create().texOffs(40, 0).addBox(5.5F, -6.0F, -2.0F, 4, 8, 4),
                    PartPose.rotation(-0.15F, 0.0F, 0.35F));
            body.addOrReplaceChild("spire_r",
                    CubeListBuilder.create().texOffs(40, 0).addBox(-9.5F, -6.0F, -2.0F, 4, 8, 4),
                    PartPose.rotation(-0.15F, 0.0F, -0.35F));

            part.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(40, 16).addBox(-5.0F, -1.0F, -3.0F, 6, 16, 6),
                    PartPose.offset(-8.5F, 0.0F, 0.0F));
            part.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(40, 16).addBox(-1.0F, -1.0F, -3.0F, 6, 16, 6),
                    PartPose.offset(8.5F, 0.0F, 0.0F));

            part.addOrReplaceChild("right_leg",
                    CubeListBuilder.create().texOffs(36, 40).addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6),
                    PartPose.offset(-4.0F, 15.0F, 0.0F));
            part.addOrReplaceChild("left_leg",
                    CubeListBuilder.create().texOffs(36, 40).addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6),
                    PartPose.offset(4.0F, 15.0F, 0.0F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull RockCrystalConstructEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.6F;
            this.rightLeg.xRot = Mth.cos(limbSwing * 0.55F) * 0.6F * limbSwingAmount;
            this.leftLeg.xRot = Mth.cos(limbSwing * 0.55F + Mth.PI) * 0.6F * limbSwingAmount;

            if (entity.getTelegraphTicks() > 0) {
                // Overhead heavy slam windup
                this.rightArm.xRot = -2.85F;
                this.leftArm.xRot = -2.85F;
            } else {
                this.rightArm.xRot = Mth.cos(limbSwing * 0.55F + Mth.PI) * 0.55F * limbSwingAmount;
                this.leftArm.xRot = Mth.cos(limbSwing * 0.55F) * 0.55F * limbSwingAmount;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack pose, @NotNull VertexConsumer vc, int light, int overlay,
                                   float r, float g, float b, float a) {
            root.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 3. Frost Crystal Hound (霜晶猎兽) — Quadruped crystal-spined ice beast
    // =========================================================================
    public static class FrostCrystalHoundModel extends EntityModel<FrostCrystalHoundEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart body;
        private final ModelPart legFL;
        private final ModelPart legFR;
        private final ModelPart legBL;
        private final ModelPart legBR;
        private final ModelPart tail;

        public FrostCrystalHoundModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.body = root.getChild("body");
            this.legFL = root.getChild("leg_fl");
            this.legFR = root.getChild("leg_fr");
            this.legBL = root.getChild("leg_bl");
            this.legBR = root.getChild("leg_br");
            this.tail = root.getChild("tail");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            PartDefinition head = part.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -3.5F, -6.0F, 7, 6, 6)
                            .texOffs(26, 0).addBox(-2.0F, -1.0F, -10.0F, 4, 3, 4),
                    PartPose.offset(0.0F, 12.5F, -7.0F));
            head.addOrReplaceChild("ear_l",
                    CubeListBuilder.create().texOffs(44, 0).addBox(2.0F, -6.5F, -2.5F, 2, 4, 2),
                    PartPose.rotation(-0.2F, 0.0F, 0.15F));
            head.addOrReplaceChild("ear_r",
                    CubeListBuilder.create().texOffs(44, 0).addBox(-4.0F, -6.5F, -2.5F, 2, 4, 2),
                    PartPose.rotation(-0.2F, 0.0F, -0.15F));

            PartDefinition body = part.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 14).addBox(-4.5F, -3.5F, -7.0F, 9, 7, 15),
                    PartPose.offset(0.0F, 13.5F, 0.0F));
            // Dorsal frost crystal spines
            body.addOrReplaceChild("spine1",
                    CubeListBuilder.create().texOffs(38, 14).addBox(-1.0F, -7.5F, -5.0F, 2, 5, 3),
                    PartPose.rotation(-0.35F, 0.0F, 0.0F));
            body.addOrReplaceChild("spine2",
                    CubeListBuilder.create().texOffs(38, 14).addBox(-1.0F, -6.5F, 0.0F, 2, 4, 3),
                    PartPose.rotation(-0.45F, 0.0F, 0.0F));

            part.addOrReplaceChild("tail",
                    CubeListBuilder.create().texOffs(0, 38).addBox(-1.5F, -1.5F, 0.0F, 3, 3, 9),
                    PartPose.offsetAndRotation(0.0F, 12.5F, 7.5F, -0.35F, 0.0F, 0.0F));

            CubeListBuilder legCube = CubeListBuilder.create().texOffs(28, 38).addBox(-1.5F, 0.0F, -1.5F, 3, 8, 3);
            part.addOrReplaceChild("leg_fl", legCube, PartPose.offset(2.8F, 16.0F, -5.0F));
            part.addOrReplaceChild("leg_fr", legCube, PartPose.offset(-2.8F, 16.0F, -5.0F));
            part.addOrReplaceChild("leg_bl", legCube, PartPose.offset(2.8F, 16.0F, 5.0F));
            part.addOrReplaceChild("leg_br", legCube, PartPose.offset(-2.8F, 16.0F, 5.0F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull FrostCrystalHoundEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            this.head.xRot = headPitch * Mth.DEG_TO_RAD;
            this.legFL.xRot = Mth.cos(limbSwing * 0.85F) * 1.1F * limbSwingAmount;
            this.legBR.xRot = Mth.cos(limbSwing * 0.85F) * 1.1F * limbSwingAmount;
            this.legFR.xRot = Mth.cos(limbSwing * 0.85F + Mth.PI) * 1.1F * limbSwingAmount;
            this.legBL.xRot = Mth.cos(limbSwing * 0.85F + Mth.PI) * 1.1F * limbSwingAmount;
            this.tail.yRot = Mth.sin(ageInTicks * 0.28F) * 0.35F;

            if (entity.getTelegraphTicks() > 0) {
                this.body.y = 15.2F; // crouch before frost lunge
                this.head.y = 14.2F;
            } else {
                this.body.y = 13.5F;
                this.head.y = 12.5F;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack pose, @NotNull VertexConsumer vc, int light, int overlay,
                                   float r, float g, float b, float a) {
            root.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 4. Ember Sentinel (余烬卫士) — Desert temple armored construct w/ floating braziers
    // =========================================================================
    public static class EmberSentinelModel extends EntityModel<EmberSentinelEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;
        private final ModelPart brazierL;
        private final ModelPart brazierR;

        public EmberSentinelModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
            this.brazierL = root.getChild("brazier_l");
            this.brazierR = root.getChild("brazier_r");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            PartDefinition head = part.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8),
                    PartPose.offset(0.0F, -1.0F, 0.0F));
            head.addOrReplaceChild("sun_crest",
                    CubeListBuilder.create().texOffs(32, 0).addBox(-5.0F, -12.0F, -1.0F, 10, 4, 2),
                    PartPose.ZERO);

            part.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 16).addBox(-5.0F, 0.0F, -3.0F, 10, 13, 6)
                            .texOffs(32, 16).addBox(-5.5F, 10.0F, -3.5F, 11, 5, 7),
                    PartPose.offset(0.0F, -1.0F, 0.0F));

            part.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(0, 38).addBox(-3.5F, -1.0F, -2.5F, 4, 13, 5),
                    PartPose.offset(-6.0F, 0.0F, 0.0F));
            part.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, -1.0F, -2.5F, 4, 13, 5),
                    PartPose.offset(6.0F, 0.0F, 0.0F));

            part.addOrReplaceChild("right_leg",
                    CubeListBuilder.create().texOffs(20, 38).addBox(-2.2F, 0.0F, -2.2F, 4, 12, 4),
                    PartPose.offset(-2.5F, 12.0F, 0.0F));
            part.addOrReplaceChild("left_leg",
                    CubeListBuilder.create().texOffs(20, 38).addBox(-1.8F, 0.0F, -2.2F, 4, 12, 4),
                    PartPose.offset(2.5F, 12.0F, 0.0F));

            // Floating fiery shoulder braziers
            part.addOrReplaceChild("brazier_l",
                    CubeListBuilder.create().texOffs(40, 38).addBox(-2.0F, -2.0F, -2.0F, 4, 4, 4),
                    PartPose.offset(8.5F, -5.0F, 0.0F));
            part.addOrReplaceChild("brazier_r",
                    CubeListBuilder.create().texOffs(40, 38).addBox(-2.0F, -2.0F, -2.0F, 4, 4, 4),
                    PartPose.offset(-8.5F, -5.0F, 0.0F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull EmberSentinelEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            this.head.xRot = headPitch * Mth.DEG_TO_RAD;
            this.rightLeg.xRot = Mth.cos(limbSwing * 0.66F) * 0.8F * limbSwingAmount;
            this.leftLeg.xRot = Mth.cos(limbSwing * 0.66F + Mth.PI) * 0.8F * limbSwingAmount;

            float bob = Mth.sin(ageInTicks * 0.14F) * 1.4F;
            this.brazierL.y = -5.0F + bob;
            this.brazierR.y = -5.0F - bob;
            this.brazierL.yRot = ageInTicks * 0.08F;
            this.brazierR.yRot = -ageInTicks * 0.08F;

            if (entity.getTelegraphTicks() > 0) {
                this.rightArm.xRot = -1.75F;
                this.leftArm.xRot = -1.75F;
            } else {
                this.rightArm.xRot = Mth.cos(limbSwing * 0.66F + Mth.PI) * 0.65F * limbSwingAmount;
                this.leftArm.xRot = Mth.cos(limbSwing * 0.66F) * 0.65F * limbSwingAmount;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack pose, @NotNull VertexConsumer vc, int light, int overlay,
                                   float r, float g, float b, float a) {
            root.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 5. Thunder Wraith (雷鸣异灵) — Floating storm specter with levitating arc rings
    // =========================================================================
    public static class ThunderWraithModel extends EntityModel<ThunderWraithEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart body;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart halo;

        public ThunderWraithModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.body = root.getChild("body");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.halo = root.getChild("halo");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            PartDefinition head = part.addOrReplaceChild("head",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -7.0F, -3.5F, 7, 7, 7),
                    PartPose.offset(0.0F, -1.0F, 0.0F));
            head.addOrReplaceChild("horn_l",
                    CubeListBuilder.create().texOffs(30, 0).addBox(2.5F, -11.0F, -1.0F, 2, 5, 2),
                    PartPose.rotation(-0.25F, 0.0F, 0.2F));
            head.addOrReplaceChild("horn_r",
                    CubeListBuilder.create().texOffs(30, 0).addBox(-4.5F, -11.0F, -1.0F, 2, 5, 2),
                    PartPose.rotation(-0.25F, 0.0F, -0.2F));

            // Flowing hovering spectral mantle (no legs!)
            part.addOrReplaceChild("body",
                    CubeListBuilder.create().texOffs(0, 16).addBox(-4.5F, 0.0F, -2.5F, 9, 12, 5)
                            .texOffs(0, 34).addBox(-3.5F, 12.0F, -2.0F, 7, 8, 4, new CubeDeformation(-0.3F)),
                    PartPose.offset(0.0F, -1.0F, 0.0F));

            part.addOrReplaceChild("right_arm",
                    CubeListBuilder.create().texOffs(32, 16).addBox(-3.0F, -1.0F, -1.5F, 3, 13, 3),
                    PartPose.offset(-5.0F, 0.0F, 0.0F));
            part.addOrReplaceChild("left_arm",
                    CubeListBuilder.create().texOffs(32, 16).addBox(0.0F, -1.0F, -1.5F, 3, 13, 3),
                    PartPose.offset(5.0F, 0.0F, 0.0F));

            // Floating thunder arc ring behind back
            part.addOrReplaceChild("halo",
                    CubeListBuilder.create()
                            .texOffs(44, 0).addBox(-7.0F, -7.0F, 0.0F, 14, 2, 2)
                            .texOffs(44, 4).addBox(-7.0F, 5.0F, 0.0F, 14, 2, 2)
                            .texOffs(44, 10).addBox(-7.0F, -5.0F, 0.0F, 2, 10, 2)
                            .texOffs(52, 10).addBox(5.0F, -5.0F, 0.0F, 2, 10, 2),
                    PartPose.offset(0.0F, 3.0F, 4.5F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull ThunderWraithEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            float floatY = Mth.sin(ageInTicks * 0.14F) * 1.5F;
            this.head.y = -1.0F + floatY;
            this.body.y = -1.0F + floatY;
            this.rightArm.y = floatY;
            this.leftArm.y = floatY;
            this.halo.y = 3.0F + floatY;
            this.halo.zRot = ageInTicks * (entity.getTelegraphTicks() > 0 ? 0.35F : 0.07F);

            this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            this.head.xRot = headPitch * Mth.DEG_TO_RAD;

            if (entity.getTelegraphTicks() > 0) {
                this.rightArm.xRot = -1.55F;
                this.leftArm.xRot = -1.55F;
                this.rightArm.yRot = 0.25F;
                this.leftArm.yRot = -0.25F;
            } else {
                this.rightArm.xRot = -0.25F + Mth.sin(ageInTicks * 0.12F) * 0.12F;
                this.leftArm.xRot = -0.25F - Mth.sin(ageInTicks * 0.12F) * 0.12F;
                this.rightArm.yRot = 0.0F;
                this.leftArm.yRot = 0.0F;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack pose, @NotNull VertexConsumer vc, int light, int overlay,
                                   float r, float g, float b, float a) {
            root.render(pose, vc, light, overlay, r, g, b, a);
        }
    }
}
