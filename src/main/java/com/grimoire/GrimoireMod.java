package com.grimoire;

import com.grimoire.config.ClientConfig;
import com.grimoire.config.ServerConfig;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModBlocks;
import com.grimoire.registry.ModEntities;
import com.grimoire.registry.ModItems;
import com.grimoire.registry.ModMenus;
import com.grimoire.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

import java.util.Objects;

@Mod(GrimoireMod.MOD_ID)
public class GrimoireMod {
    public static final String MOD_ID = "grimoire";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static ResourceLocation id(String path) {
        return Objects.requireNonNull(ResourceLocation.tryBuild(MOD_ID, path));
    }

    public GrimoireMod(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModEntities.register(modEventBus);
        ModMenus.register(modEventBus);
        ModSounds.register(modEventBus);

        modEventBus.addListener(this::onCommonSetup);

        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, "grimoire-server.toml");
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, "grimoire-client.toml");

        // Register Forge Mods -> Config screen on client only (strict dedicated-server safety)
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.grimoire.client.GrimoireConfigScreen.registerFactory(context)
        );

        LOGGER.info("Project Grimoire v0.5.0 (Age of Fallen Realms) registered.");
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(NetworkHandler::register);
    }
}
