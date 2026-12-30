package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.entity.ArcaniteShardcasterEntity;
import com.grimoire.entity.CrystalStalkerEntity;
import com.grimoire.entity.GravityWardenEntity;
import com.grimoire.entity.HeartOfTheVeinEntity;
import com.grimoire.entity.ResonancePillarEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * Original 3D EntityModels for all 5 D-Rank Abyssal Vein entities (v0.5.0 Stage D):
 * - Crystal Stalker (晶骸潜行者)
 * - Arcanite Shardcaster (魔晶投射体)
 * - Gravity Warden (重力守卫)
 * - Resonance Pillar (共鸣晶柱)
 * - Heart of the Vein [D+ Boss] (矿脉之心)
 */
public final class GrimoireDMobModels {
    public static final ModelLayerLocation CRYSTAL_STALKER_LAYER =
            new ModelLayerLocation(GrimoireMod.id("crystal_stalker"), "main");
    public static final ModelLayerLocation ARCANITE_SHARDCASTER_LAYER =
            new ModelLayerLocation(GrimoireMod.id("arcanite_shardcaster"), "main");
    public static final ModelLayerLocation GRAVITY_WARDEN_LAYER =
            new ModelLayerLocation(GrimoireMod.id("gravity_warden"), "main");
    public static final ModelLayerLocation RESONANCE_PILLAR_LAYER =
            new ModelLayerLocation(GrimoireMod.id("resonance_pillar"), "main");
    public static final ModelLayerLocation HEART_OF_THE_VEIN_LAYER =
            new ModelLayerLocation(GrimoireMod.id("heart_of_the_vein"), "main");

    private GrimoireDMobModels() {}

    // 1. Crystal Stalker — Sleek jagged amethyst-obsidian hunter with dorsal crystal blades
    public static class CrystalStalkerModel extends EntityModel<CrystalStalkerEntity> {
        private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;

        public CrystalStalkerModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition p = mesh.getRoot();
            p.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-3.5F, -7.0F, -4.0F, 7, 7, 8)
                    .texOffs(30, 0).addBox(-1.0F, -11.0F, -1.0F, 2, 5, 4),
                    PartPose.offset(0.0F, 0.0F, -1.5F));
            PartDefinition body = p.addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(0, 16).addBox(-4.5F, 0.0F, -3.0F, 9, 12, 6),
                    PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.16F, 0.0F, 0.0F));
            body.addOrReplaceChild("back_crystal", CubeListBuilder.create()
                    .texOffs(32, 16).addBox(-2.0F, -3.0F, 2.5F, 4, 8, 3),
                    PartPose.rotation(-0.35F, 0.0F, 0.0F));
            p.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(0, 36).addBox(-3.0F, -1.0F, -2.0F, 3, 14, 4), PartPose.offset(-5.0F, 1.0F, 0.0F));
            p.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(0, 36).addBox(0.0F, -1.0F, -2.0F, 3, 14, 4), PartPose.offset(5.0F, 1.0F, 0.0F));
            p.addOrReplaceChild("right_leg", CubeListBuilder.create()
                    .texOffs(18, 36).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4), PartPose.offset(-2.5F, 12.0F, 0.0F));
            p.addOrReplaceChild("left_leg", CubeListBuilder.create()
                    .texOffs(18, 36).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4), PartPose.offset(2.5F, 12.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull CrystalStalkerEntity e, float swing, float amt, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            rightLeg.xRot = Mth.cos(swing * 0.75F) * 0.9F * amt;
            leftLeg.xRot = Mth.cos(swing * 0.75F + Mth.PI) * 0.9F * amt;
            if (e.getTelegraphTicks() > 0) {
                rightArm.xRot = -1.9F; leftArm.xRot = -1.9F;
            } else {
                rightArm.xRot = Mth.cos(swing * 0.75F + Mth.PI) * 0.85F * amt - 0.35F;
                leftArm.xRot = Mth.cos(swing * 0.75F) * 0.85F * amt - 0.35F;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack ps, @NotNull VertexConsumer vc, int l, int o, float r, float g, float b, float a) {
            root.render(ps, vc, l, o, r, g, b, a);
        }
    }

    // 2. Arcanite Shardcaster — Floating crystal core encircled by orbiting shard prisms
    public static class ArcaniteShardcasterModel extends EntityModel<ArcaniteShardcasterEntity> {
        private final ModelPart root, core, orbitRing;

        public ArcaniteShardcasterModel(ModelPart root) {
            this.root = root;
            this.core = root.getChild("core");
            this.orbitRing = root.getChild("orbit_ring");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition p = mesh.getRoot();
            p.addOrReplaceChild("core", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 16, 8)
                    .texOffs(0, 26).addBox(-2.5F, -15.0F, -2.5F, 5, 5, 5)
                    .texOffs(22, 26).addBox(-2.5F, 6.0F, -2.5F, 5, 5, 5),
                    PartPose.offset(0.0F, 7.0F, 0.0F));
            p.addOrReplaceChild("orbit_ring", CubeListBuilder.create()
                    .texOffs(34, 0).addBox(8.0F, -4.0F, -2.0F, 3, 9, 4)
                    .texOffs(34, 0).addBox(-11.0F, -4.0F, -2.0F, 3, 9, 4)
                    .texOffs(34, 16).addBox(-2.0F, -4.0F, 8.0F, 4, 9, 3)
                    .texOffs(34, 16).addBox(-2.0F, -4.0F, -11.0F, 4, 9, 3),
                    PartPose.offset(0.0F, 7.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull ArcaniteShardcasterEntity e, float swing, float amt, float age, float yaw, float pitch) {
            float bob = Mth.sin(age * 0.14F) * 1.8F;
            core.y = 7.0F + bob;
            core.yRot = yaw * Mth.DEG_TO_RAD;
            orbitRing.y = 7.0F - bob * 0.5F;
            orbitRing.yRot = age * (e.getTelegraphTicks() > 0 ? 0.34F : 0.09F);
            orbitRing.xRot = Mth.sin(age * 0.08F) * 0.25F;
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack ps, @NotNull VertexConsumer vc, int l, int o, float r, float g, float b, float a) {
            root.render(ps, vc, l, o, r, g, b, a);
        }
    }

    // 3. Gravity Warden — Colossal armored obsidian-amethyst sentinel with floating gravity halo
    public static class GravityWardenModel extends EntityModel<GravityWardenEntity> {
        private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg, gravRing;

        public GravityWardenModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
            this.gravRing = root.getChild("grav_ring");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition p = mesh.getRoot();
            p.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4.5F, -8.0F, -4.5F, 9, 8, 9), PartPose.offset(0.0F, -9.0F, 0.0F));
            p.addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(0, 18).addBox(-8.0F, 0.0F, -5.0F, 16, 16, 10), PartPose.offset(0.0F, -9.0F, 0.0F));
            p.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(42, 18).addBox(-5.0F, -2.0F, -3.0F, 5, 19, 6), PartPose.offset(-8.5F, -7.0F, 0.0F));
            p.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(42, 18).addBox(0.0F, -2.0F, -3.0F, 5, 19, 6), PartPose.offset(8.5F, -7.0F, 0.0F));
            p.addOrReplaceChild("right_leg", CubeListBuilder.create()
                    .texOffs(0, 44).addBox(-3.5F, 0.0F, -3.5F, 7, 17, 7), PartPose.offset(-4.0F, 7.0F, 0.0F));
            p.addOrReplaceChild("left_leg", CubeListBuilder.create()
                    .texOffs(0, 44).addBox(-3.5F, 0.0F, -3.5F, 7, 17, 7), PartPose.offset(4.0F, 7.0F, 0.0F));
            p.addOrReplaceChild("grav_ring", CubeListBuilder.create()
                    .texOffs(36, 0).addBox(-9.0F, -1.0F, -9.0F, 18, 2, 2)
                    .texOffs(36, 4).addBox(-9.0F, -1.0F, 7.0F, 18, 2, 2)
                    .texOffs(36, 8).addBox(-9.0F, -1.0F, -7.0F, 2, 2, 14)
                    .texOffs(36, 8).addBox(7.0F, -1.0F, -7.0F, 2, 2, 14),
                    PartPose.offset(0.0F, -12.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull GravityWardenEntity e, float swing, float amt, float age, float yaw, float pitch) {
            head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F;
            rightLeg.xRot = Mth.cos(swing * 0.5F) * 0.6F * amt;
            leftLeg.xRot = Mth.cos(swing * 0.5F + Mth.PI) * 0.6F * amt;
            gravRing.yRot = age * (e.getTelegraphTicks() > 0 ? 0.28F : 0.06F);
            if (e.getTelegraphTicks() > 0) {
                rightArm.xRot = -2.65F; leftArm.xRot = -2.65F;
            } else {
                rightArm.xRot = Mth.cos(swing * 0.5F + Mth.PI) * 0.55F * amt;
                leftArm.xRot = Mth.cos(swing * 0.5F) * 0.55F * amt;
            }
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack ps, @NotNull VertexConsumer vc, int l, int o, float r, float g, float b, float a) {
            root.render(ps, vc, l, o, r, g, b, a);
        }
    }

    // 4. Resonance Pillar — Towering crystalline obelisk with levitating crown crystal
    public static class ResonancePillarModel extends EntityModel<ResonancePillarEntity> {
        private final ModelPart root, crown;

        public ResonancePillarModel(ModelPart root) {
            this.root = root;
            this.crown = root.getChild("crown");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition p = mesh.getRoot();
            p.addOrReplaceChild("base", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-7.0F, 14.0F, -7.0F, 14, 10, 14)
                    .texOffs(0, 24).addBox(-5.0F, -14.0F, -5.0F, 10, 28, 10),
                    PartPose.ZERO);
            p.addOrReplaceChild("crown", CubeListBuilder.create()
                    .texOffs(40, 24).addBox(-4.0F, -4.0F, -4.0F, 8, 12, 8),
                    PartPose.offset(0.0F, -22.0F, 0.0F));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(@NotNull ResonancePillarEntity e, float swing, float amt, float age, float yaw, float pitch) {
            crown.y = -22.0F + Mth.sin(age * 0.14F) * 2.0F;
            crown.yRot = age * 0.08F;
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack ps, @NotNull VertexConsumer vc, int l, int o, float r, float g, float b, float a) {
            root.render(ps, vc, l, o, r, g, b, a);
        }
    }

    // 5. Heart of the Vein [D+ Boss] — Towering levitating crystalline monolith core w/ dual gyroscopic rings
    public static class HeartOfTheVeinModel extends EntityModel<HeartOfTheVeinEntity> {
        private final ModelPart root, core, ringOuter, ringInner, arms;

        public HeartOfTheVeinModel(ModelPart root) {
            this.root = root;
            this.core = root.getChild("core");
            this.ringOuter = root.getChild("ring_outer");
            this.ringInner = root.getChild("ring_inner");
            this.arms = root.getChild("arms");
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition p = mesh.getRoot();
            p.addOrReplaceChild("core", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-7.0F, -14.0F, -7.0F, 14, 24, 14)
                    .texOffs(0, 38).addBox(-5.0F, -22.0F, -5.0F, 10, 8, 10)
                    .texOffs(0, 38).addBox(-5.0F, 10.0F, -5.0F, 10, 8, 10),
                    PartPose.offset(0.0F, -4.0F, 0.0F));
            p.addOrReplaceChild("ring_outer", CubeListBuilder.create()
                    .texOffs(40, 0).addBox(-16.0F, -2.0F, -16.0F, 32, 4, 3)
                    .texOffs(40, 0).addBox(-16.0F, -2.0F, 13.0F, 32, 4, 3)
                    .texOffs(40, 10).addBox(-16.0F, -2.0F, -13.0F, 3, 4, 26)
                    .texOffs(40, 10).addBox(13.0F, -2.0F, -13.0F, 3, 4, 26),
                    PartPose.offset(0.0F, -4.0F, 0.0F));
            p.addOrReplaceChild("ring_inner", CubeListBuilder.create()
                    .texOffs(40, 42).addBox(-11.0F, -1.5F, -11.0F, 22, 3, 2)
                    .texOffs(40, 42).addBox(-11.0F, -1.5F, 9.0F, 22, 3, 2),
                    PartPose.offset(0.0F, -4.0F, 0.0F));
            p.addOrReplaceChild("arms", CubeListBuilder.create()
                    .texOffs(20, 38).addBox(-15.0F, -10.0F, -3.0F, 5, 18, 6)
                    .texOffs(20, 38).addBox(10.0F, -10.0F, -3.0F, 5, 18, 6),
                    PartPose.offset(0.0F, -4.0F, 0.0F));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(@NotNull HeartOfTheVeinEntity e, float swing, float amt, float age, float yaw, float pitch) {
            boolean p2 = e.getBossPhase() == HeartOfTheVeinEntity.PHASE_2_UNLEASHED;
            float speed = (e.getTelegraphTicks() > 0 ? 3.2F : (p2 ? 1.8F : 1.0F));
            float bob = Mth.sin(age * 0.10F) * 2.2F;
            core.y = -4.0F + bob;
            core.yRot = yaw * Mth.DEG_TO_RAD;
            ringOuter.y = -4.0F + bob;
            ringOuter.yRot = age * 0.05F * speed;
            ringOuter.xRot = 0.42F + Mth.sin(age * 0.07F) * 0.25F;
            ringInner.y = -4.0F - bob * 0.5F;
            ringInner.zRot = age * 0.09F * speed;
            ringInner.yRot = -age * 0.07F * speed;
            arms.y = -4.0F + bob * 0.6F;
            arms.xRot = e.getTelegraphTicks() > 0 ? -1.45F : Mth.sin(age * 0.12F) * 0.18F;
        }

        @Override
        public void renderToBuffer(@NotNull PoseStack ps, @NotNull VertexConsumer vc, int l, int o, float r, float g, float b, float a) {
            root.render(ps, vc, l, o, r, g, b, a);
        }
    }
}
