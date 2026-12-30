package com.grimoire.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Isolated client-side item extension provider for AncientGrimoireItem:
 * - Supplies custom 3D GrimoireRenderer (BEWLR)
 * - Supplies custom two-handed third-person chanting pose (HumanoidModel.ArmPose)
 */
public final class ClientItemExtensionsBridge {
    private static final HumanoidModel.ArmPose GRIMOIRE_CHANT_POSE = HumanoidModel.ArmPose.create(
            "GRIMOIRE_WORLD_SEVERANCE",
            true,
            (model, entity, arm) -> {
                // Two-handed solemn tome-holding pose in third-person view
                model.rightArm.xRot = -0.95F + model.head.xRot * 0.25F;
                model.rightArm.yRot = -0.32F + model.head.yRot * 0.35F;
                model.leftArm.xRot = -0.95F + model.head.xRot * 0.25F;
                model.leftArm.yRot = 0.32F + model.head.yRot * 0.35F;
            }
    );

    private ClientItemExtensionsBridge() {}

    public static void initialize(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public @NotNull BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return CastingAnimationHandler.getOrCreateRenderer();
            }

            @Override
            public @Nullable HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                if (entity.isUsingItem() && entity.getUseItem() == stack) {
                    return GRIMOIRE_CHANT_POSE;
                }
                return HumanoidModel.ArmPose.ITEM;
            }
        });
    }
}
