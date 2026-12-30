package com.grimoire.client.render;

import com.grimoire.entity.GrimoireDungeonMob;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * Unified shader-safe MobRenderer for all original Grimoire dungeon entities (v0.5.0).
 * Adds a crisp subtle expansion pulse when a mob is winding up a telegraphed special attack.
 */
public class GrimoireMobRenderer<T extends GrimoireDungeonMob, M extends EntityModel<T>> extends MobRenderer<T, M> {
    private final ResourceLocation texture;
    private final float baseScale;

    public GrimoireMobRenderer(
            EntityRendererProvider.Context ctx, M model, float shadowRadius,
            ResourceLocation texture, float baseScale
    ) {
        super(ctx, model, shadowRadius);
        this.texture = texture;
        this.baseScale = baseScale;
    }

    @Override
    protected void scale(@NotNull T entity, @NotNull PoseStack poseStack, float partialTick) {
        float s = baseScale;
        int tele = entity.getTelegraphTicks();
        if (tele > 0) {
            float pulse = 1.0F + 0.06F * Mth.sin((entity.tickCount + partialTick) * 0.9F);
            s *= pulse;
        }
        poseStack.scale(s, s, s);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull T entity) {
        return texture;
    }
}
