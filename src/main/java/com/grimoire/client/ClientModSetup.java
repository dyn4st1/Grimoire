package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.grimoire.client.gui.MagicEquipmentScreen;
import com.grimoire.client.render.GrimoireDMobModels;
import com.grimoire.client.render.GrimoireMobModels;
import com.grimoire.client.render.GrimoireMobRenderer;
import com.grimoire.client.render.MagicEquipmentLayer;
import com.grimoire.client.render.MagicEquipmentModels;
import com.grimoire.registry.ModEntities;
import com.grimoire.registry.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-side MOD-bus registration for MenuScreens, original entity renderers/models,
 * and independent 3D Magic Equipment player layers (v0.5.0).
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModSetup {
    private ClientModSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() ->
                MenuScreens.register(ModMenus.MAGIC_EQUIPMENT_MENU.get(), MagicEquipmentScreen::new)
        );
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        // E-Rank Original Monsters
        event.registerLayerDefinition(GrimoireMobModels.WITHERED_TREANT_LAYER,
                GrimoireMobModels.WitheredTreantModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireMobModels.ROCK_CRYSTAL_CONSTRUCT_LAYER,
                GrimoireMobModels.RockCrystalConstructModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireMobModels.FROST_CRYSTAL_HOUND_LAYER,
                GrimoireMobModels.FrostCrystalHoundModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireMobModels.EMBER_SENTINEL_LAYER,
                GrimoireMobModels.EmberSentinelModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireMobModels.THUNDER_WRAITH_LAYER,
                GrimoireMobModels.ThunderWraithModel::createBodyLayer);

        // D-Rank Abyssal Vein Original Entities
        event.registerLayerDefinition(GrimoireDMobModels.CRYSTAL_STALKER_LAYER,
                GrimoireDMobModels.CrystalStalkerModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireDMobModels.ARCANITE_SHARDCASTER_LAYER,
                GrimoireDMobModels.ArcaniteShardcasterModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireDMobModels.GRAVITY_WARDEN_LAYER,
                GrimoireDMobModels.GravityWardenModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireDMobModels.RESONANCE_PILLAR_LAYER,
                GrimoireDMobModels.ResonancePillarModel::createBodyLayer);
        event.registerLayerDefinition(GrimoireDMobModels.HEART_OF_THE_VEIN_LAYER,
                GrimoireDMobModels.HeartOfTheVeinModel::createBodyLayer);

        // 3D Player Magic Equipment Models
        event.registerLayerDefinition(MagicEquipmentModels.CROWN_LAYER,
                MagicEquipmentModels.CrownModel::createBodyLayer);
        event.registerLayerDefinition(MagicEquipmentModels.CLOAK_LAYER,
                MagicEquipmentModels.CloakModel::createBodyLayer);
        event.registerLayerDefinition(MagicEquipmentModels.FULL_ARMOR_LAYER,
                MagicEquipmentModels.FullArmorModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.WITHERED_TREANT.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireMobModels.WitheredTreantModel(ctx.bakeLayer(GrimoireMobModels.WITHERED_TREANT_LAYER)),
                        0.65F, GrimoireMod.id("textures/entity/withered_treant.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.ROCK_CRYSTAL_CONSTRUCT.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireMobModels.RockCrystalConstructModel(ctx.bakeLayer(GrimoireMobModels.ROCK_CRYSTAL_CONSTRUCT_LAYER)),
                        0.75F, GrimoireMod.id("textures/entity/rock_crystal_construct.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.FROST_CRYSTAL_HOUND.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireMobModels.FrostCrystalHoundModel(ctx.bakeLayer(GrimoireMobModels.FROST_CRYSTAL_HOUND_LAYER)),
                        0.55F, GrimoireMod.id("textures/entity/frost_crystal_hound.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.EMBER_SENTINEL.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireMobModels.EmberSentinelModel(ctx.bakeLayer(GrimoireMobModels.EMBER_SENTINEL_LAYER)),
                        0.60F, GrimoireMod.id("textures/entity/ember_sentinel.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.THUNDER_WRAITH.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireMobModels.ThunderWraithModel(ctx.bakeLayer(GrimoireMobModels.THUNDER_WRAITH_LAYER)),
                        0.50F, GrimoireMod.id("textures/entity/thunder_wraith.png"), 1.0F));

        // D-Rank Abyssal Vein Renderers
        event.registerEntityRenderer(ModEntities.CRYSTAL_STALKER.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireDMobModels.CrystalStalkerModel(ctx.bakeLayer(GrimoireDMobModels.CRYSTAL_STALKER_LAYER)),
                        0.55F, GrimoireMod.id("textures/entity/crystal_stalker.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.ARCANITE_SHARDCASTER.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireDMobModels.ArcaniteShardcasterModel(ctx.bakeLayer(GrimoireDMobModels.ARCANITE_SHARDCASTER_LAYER)),
                        0.50F, GrimoireMod.id("textures/entity/arcanite_shardcaster.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.GRAVITY_WARDEN.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireDMobModels.GravityWardenModel(ctx.bakeLayer(GrimoireDMobModels.GRAVITY_WARDEN_LAYER)),
                        0.80F, GrimoireMod.id("textures/entity/gravity_warden.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.RESONANCE_PILLAR.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireDMobModels.ResonancePillarModel(ctx.bakeLayer(GrimoireDMobModels.RESONANCE_PILLAR_LAYER)),
                        0.70F, GrimoireMod.id("textures/entity/resonance_pillar.png"), 1.0F));
        event.registerEntityRenderer(ModEntities.HEART_OF_THE_VEIN.get(), ctx ->
                new GrimoireMobRenderer<>(ctx,
                        new GrimoireDMobModels.HeartOfTheVeinModel(ctx.bakeLayer(GrimoireDMobModels.HEART_OF_THE_VEIN_LAYER)),
                        1.25F, GrimoireMod.id("textures/entity/heart_of_the_vein.png"), 1.15F));
    }

    @SubscribeEvent
    public static void onAddPlayerLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            if (event.getSkin(skin) instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new MagicEquipmentLayer(playerRenderer, event.getEntityModels()));
            }
        }
    }
}
