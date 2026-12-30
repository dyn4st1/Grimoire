package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Original sculpted 3D models for Grimoire independent Magic Equipment (v0.5.0):
 * 1. {@link CrownModel} — Ornate horned magic circlet/crown (Head slot)
 * 2. {@link CloakModel} — Flowing draped shoulder-mantle + segmented swinging cloak (Chest cloak items)
 * 3. {@link FullArmorModel} — Full-silhouette stylized magic armor with pauldrons, core plate, sash & tassets
 *
 * Magic boots intentionally use {@code ModelStyle.NONE} (no bulky 3D foot boxes!).
 */
public final class MagicEquipmentModels {
    public static final ModelLayerLocation CROWN_LAYER =
            new ModelLayerLocation(GrimoireMod.id("magic_crown"), "main");
    public static final ModelLayerLocation CLOAK_LAYER =
            new ModelLayerLocation(GrimoireMod.id("magic_cloak"), "main");
    public static final ModelLayerLocation FULL_ARMOR_LAYER =
            new ModelLayerLocation(GrimoireMod.id("magic_full_armor"), "main");

    private MagicEquipmentModels() {}

    // =========================================================================
    // 1. Magic Crown (Head Slot — e.g. Ember Crown)
    // =========================================================================
    public static class CrownModel {
        private final ModelPart headAnchor;

        public CrownModel(ModelPart root) {
            this.headAnchor = root.getChild("head");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            PartDefinition head = part.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
            // Sculpted circlet ring cleanly clear of player skin & hat layer (+0.55 deformation)
            head.addOrReplaceChild("band_front",
                    CubeListBuilder.create().texOffs(0, 0).addBox(-4.6F, -8.3F, -4.8F, 9.2F, 2.0F, 1.0F),
                    PartPose.ZERO);
            head.addOrReplaceChild("band_back",
                    CubeListBuilder.create().texOffs(0, 4).addBox(-4.6F, -8.0F, 3.8F, 9.2F, 1.6F, 1.0F),
                    PartPose.ZERO);
            head.addOrReplaceChild("band_left",
                    CubeListBuilder.create().texOffs(0, 8).addBox(3.8F, -8.1F, -4.2F, 1.0F, 1.8F, 8.4F),
                    PartPose.ZERO);
            head.addOrReplaceChild("band_right",
                    CubeListBuilder.create().texOffs(0, 8).addBox(-4.8F, -8.1F, -4.2F, 1.0F, 1.8F, 8.4F),
                    PartPose.ZERO);

            // Central solar/ember spire & flanking wing-horns
            head.addOrReplaceChild("crest_center",
                    CubeListBuilder.create().texOffs(22, 0).addBox(-1.4F, -11.8F, -5.0F, 2.8F, 3.8F, 1.2F),
                    PartPose.rotation(-0.18F, 0.0F, 0.0F));
            head.addOrReplaceChild("horn_left",
                    CubeListBuilder.create().texOffs(32, 0).addBox(3.2F, -11.2F, -4.2F, 1.5F, 3.8F, 1.5F),
                    PartPose.rotation(-0.22F, 0.0F, 0.34F));
            head.addOrReplaceChild("horn_right",
                    CubeListBuilder.create().texOffs(32, 0).addBox(-4.7F, -11.2F, -4.2F, 1.5F, 3.8F, 1.5F),
                    PartPose.rotation(-0.22F, 0.0F, -0.34F));

            return LayerDefinition.create(mesh, 64, 32);
        }

        public void render(PlayerModel<AbstractClientPlayer> parent, PoseStack pose, VertexConsumer vc,
                           int light, int overlay, float r, float g, float b, float a) {
            headAnchor.copyFrom(parent.head);
            headAnchor.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 2. Flowing Magic Cloak (Chest Slot — Rift Cloak / Voidphase Cloak)
    // =========================================================================
    public static class CloakModel {
        private final ModelPart mantle;
        private final ModelPart upperDrape;
        private final ModelPart lowerDrape;
        private final ModelPart collar;
        private final ModelPart scarfL;
        private final ModelPart scarfR;

        public CloakModel(ModelPart root) {
            this.mantle = root.getChild("mantle");
            this.collar = this.mantle.getChild("collar");
            this.upperDrape = this.mantle.getChild("upper_drape");
            this.lowerDrape = this.upperDrape.getChild("lower_drape");
            this.scarfL = this.mantle.getChild("scarf_l");
            this.scarfR = this.mantle.getChild("scarf_r");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            // Anchored to torso; broad ornate shoulder mantle + front clasp + trailing multi-segment cape
            PartDefinition mantle = part.addOrReplaceChild("mantle",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-5.4F, -0.6F, -2.7F, 10.8F, 3.6F, 5.6F)
                            // Sculpted left & right draped shoulder wings
                            .texOffs(0, 10).addBox(4.8F, -0.8F, -2.8F, 3.8F, 4.2F, 5.6F)
                            .texOffs(0, 10).addBox(-8.6F, -0.8F, -2.8F, 3.8F, 4.2F, 5.6F)
                            // Luminous chest clasp medallion
                            .texOffs(34, 0).addBox(-1.6F, 1.0F, -3.1F, 3.2F, 2.4F, 0.8F),
                    PartPose.ZERO);

            mantle.addOrReplaceChild("collar",
                    CubeListBuilder.create()
                            .texOffs(20, 10).addBox(-4.8F, -3.2F, 1.6F, 9.6F, 3.0F, 1.4F)
                            .texOffs(20, 15).addBox(3.8F, -2.4F, -1.8F, 1.2F, 2.4F, 4.0F)
                            .texOffs(20, 15).addBox(-5.0F, -2.4F, -1.8F, 1.2F, 2.4F, 4.0F),
                    PartPose.ZERO);

            // Front arcane stole / side drapery
            mantle.addOrReplaceChild("scarf_l",
                    CubeListBuilder.create().texOffs(44, 0).addBox(1.8F, 2.4F, -2.85F, 2.6F, 10.0F, 0.9F),
                    PartPose.ZERO);
            mantle.addOrReplaceChild("scarf_r",
                    CubeListBuilder.create().texOffs(44, 0).addBox(-4.4F, 2.4F, -2.85F, 2.6F, 10.0F, 0.9F),
                    PartPose.ZERO);

            // Upper cloak back panel — pivots cleanly behind shoulder blades
            PartDefinition upperDrape = mantle.addOrReplaceChild("upper_drape",
                    CubeListBuilder.create().texOffs(0, 22).addBox(-5.8F, 0.0F, 0.0F, 11.6F, 10.5F, 1.1F),
                    PartPose.offset(0.0F, 1.2F, 2.45F));

            // Lower flowing cloak hem — secondary pendulum joint for fluid motion!
            upperDrape.addOrReplaceChild("lower_drape",
                    CubeListBuilder.create().texOffs(0, 35).addBox(-6.6F, 0.0F, -0.1F, 13.2F, 10.5F, 1.0F),
                    PartPose.offset(0.0F, 10.2F, 0.1F));

            return LayerDefinition.create(mesh, 64, 64);
        }

        public void render(
                AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parent,
                float partialTick, boolean isCasting,
                PoseStack pose, VertexConsumer vc, int light, int overlay,
                float r, float g, float b, float a
        ) {
            mantle.copyFrom(parent.body);

            // Compute natural dynamic sway from horizontal speed, vertical jump velocity, yaw turn & casting!
            double dx = Mth.lerp(partialTick, player.xCloakO, player.xCloak) - Mth.lerp(partialTick, player.xo, player.getX());
            double dy = Mth.lerp(partialTick, player.yCloakO, player.yCloak) - Mth.lerp(partialTick, player.yo, player.getY());
            double dz = Mth.lerp(partialTick, player.zCloakO, player.zCloak) - Mth.lerp(partialTick, player.zo, player.getZ());

            float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            double sinY = Mth.sin(bodyYaw * Mth.DEG_TO_RAD);
            double cosY = -Mth.cos(bodyYaw * Mth.DEG_TO_RAD);

            float forwardPull = (float) Math.max(0.0, (dx * sinY + dz * cosY) * 1.45);
            float verticalLift = Mth.clamp((float) (-dy * 0.45), -0.12F, 0.52F);
            float sideSwing = Mth.clamp((float) ((dx * cosY - dz * sinY) * 1.15), -0.32F, 0.32F);
            float age = player.tickCount + partialTick;
            float ambientWave = Mth.sin(age * 0.11F) * 0.045F;

            float castingBillow = isCasting ? (0.18F + Mth.sin(age * 0.35F) * 0.05F) : 0.0F;
            float crouchLift = player.isCrouching() ? 0.22F : 0.0F;

            float upperAngle = Mth.clamp(0.11F + forwardPull + verticalLift + castingBillow + crouchLift + ambientWave,
                    0.06F, 1.12F);
            float lowerAngle = Mth.clamp(0.08F + forwardPull * 0.65F + verticalLift * 0.5F + castingBillow * 0.7F
                    + Mth.sin(age * 0.11F - 0.8F) * 0.065F, -0.05F, 0.75F);

            upperDrape.xRot = upperAngle;
            upperDrape.zRot = sideSwing * 0.45F;
            lowerDrape.xRot = lowerAngle;
            lowerDrape.zRot = sideSwing * 0.35F;

            // Gentle counter-sway on front stole panels
            float stoleLift = Mth.clamp(-forwardPull * 0.18F + castingBillow * 0.35F, -0.25F, 0.22F);
            scarfL.xRot = stoleLift + ambientWave * 0.5F;
            scarfR.xRot = stoleLift - ambientWave * 0.5F;

            // Slight dramatic collar tilt while casting
            collar.xRot = isCasting ? -0.08F : 0.0F;

            mantle.render(pose, vc, light, overlay, r, g, b, a);
        }
    }

    // =========================================================================
    // 3. Full-Silhouette Magic Armor (Chest Slot — Stoneheart / Heavy Crystal)
    //    Includes sculpted chestplate, glowing core, layered pauldrons, bracers,
    //    waist sash, and armored leg tassets (without occupying leg/boot slots!).
    // =========================================================================
    public static class FullArmorModel {
        private final ModelPart body;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        public FullArmorModel(ModelPart root) {
            this.body = root.getChild("body");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition part = mesh.getRoot();

            // Sculpted breastplate, core gem, back crystal plates, and belt sash
            part.addOrReplaceChild("body",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.4F, -0.2F, -2.5F, 8.8F, 12.2F, 5.0F)
                            // Chest core relief plate
                            .texOffs(28, 0).addBox(-2.6F, 1.4F, -3.1F, 5.2F, 5.0F, 1.0F)
                            // Armored belt + front battle-skirt tabard
                            .texOffs(0, 18).addBox(-4.7F, 9.6F, -2.85F, 9.4F, 2.8F, 5.7F)
                            .texOffs(28, 8).addBox(-2.2F, 12.2F, -2.9F, 4.4F, 5.6F, 0.8F)
                            // Back spine crystal ridge
                            .texOffs(42, 0).addBox(-2.0F, 1.0F, 2.4F, 4.0F, 8.0F, 1.4F),
                    PartPose.ZERO);

            // Layered sculpted pauldrons + forearm bracers
            part.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 28).addBox(-3.6F, -2.6F, -2.6F, 5.2F, 5.4F, 5.2F)
                            .texOffs(22, 28).addBox(-3.3F, 4.8F, -2.35F, 4.6F, 4.4F, 4.7F),
                    PartPose.ZERO);
            part.addOrReplaceChild("left_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 28).addBox(-1.6F, -2.6F, -2.6F, 5.2F, 5.4F, 5.2F)
                            .texOffs(22, 28).addBox(-1.3F, 4.8F, -2.35F, 4.6F, 4.4F, 4.7F),
                    PartPose.ZERO);

            // Decorative thigh tassets & knee guards (moves naturally with legs!)
            part.addOrReplaceChild("right_leg",
                    CubeListBuilder.create()
                            .texOffs(0, 40).addBox(-2.45F, 0.0F, -2.45F, 4.9F, 7.6F, 4.9F, new CubeDeformation(0.05F))
                            .texOffs(22, 40).addBox(-1.9F, 5.2F, -2.85F, 3.8F, 2.6F, 0.8F),
                    PartPose.ZERO);
            part.addOrReplaceChild("left_leg",
                    CubeListBuilder.create()
                            .texOffs(0, 40).addBox(-2.45F, 0.0F, -2.45F, 4.9F, 7.6F, 4.9F, new CubeDeformation(0.05F))
                            .texOffs(22, 40).addBox(-1.9F, 5.2F, -2.85F, 3.8F, 2.6F, 0.8F),
                    PartPose.ZERO);

            return LayerDefinition.create(mesh, 64, 64);
        }

        public void render(PlayerModel<AbstractClientPlayer> parent, PoseStack pose, VertexConsumer vc,
                           int light, int overlay, float r, float g, float b, float a) {
            body.copyFrom(parent.body);
            rightArm.copyFrom(parent.rightArm);
            leftArm.copyFrom(parent.leftArm);
            rightLeg.copyFrom(parent.rightLeg);
            leftLeg.copyFrom(parent.leftLeg);

            body.render(pose, vc, light, overlay, r, g, b, a);
            rightArm.render(pose, vc, light, overlay, r, g, b, a);
            leftArm.render(pose, vc, light, overlay, r, g, b, a);
            rightLeg.render(pose, vc, light, overlay, r, g, b, a);
            leftLeg.render(pose, vc, light, overlay, r, g, b, a);
        }
    }
}
