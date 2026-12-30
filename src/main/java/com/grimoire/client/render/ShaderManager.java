package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * Manages loading, reloading, and failure-safe lifecycle for the World Severance GLSL ShaderInstance.
 * Automatically re-runs on F3+T resource reloads and never crashes Minecraft if shader compilation fails.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ShaderManager {
    private static final ResourceLocation SEVERANCE_SHADER_ID = GrimoireMod.id("world_severance");

    private static ShaderInstance worldSeveranceShader;
    private static boolean shaderFailed = false;

    private ShaderManager() {}

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        shaderFailed = false;
        worldSeveranceShader = null;

        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            SEVERANCE_SHADER_ID,
                            DefaultVertexFormat.POSITION_TEX
                    ),
                    shader -> {
                        worldSeveranceShader = shader;
                        shaderFailed = false;
                        GrimoireMod.LOGGER.info("Loaded World Severance GLSL post-processing shader.");
                    }
            );
        } catch (Exception ex) {
            shaderFailed = true;
            worldSeveranceShader = null;
            GrimoireMod.LOGGER.error(
                    "Failed to initialize World Severance GLSL shader; gracefully falling back to 2D fissure overlay.",
                    ex
            );
        }

        // Release stale FBO and cleanly reset active casting/audio state on resource reload
        SeverancePostProcessor.releaseGpuResources();
        com.grimoire.client.ClientCastingManager.onResourceReload();
    }

    public static @Nullable ShaderInstance getWorldSeveranceShader() {
        return shaderFailed ? null : worldSeveranceShader;
    }

    public static boolean isShaderHealthy() {
        return !shaderFailed && worldSeveranceShader != null;
    }

    public static void markRuntimeFailure(Throwable cause) {
        if (!shaderFailed) {
            shaderFailed = true;
            GrimoireMod.LOGGER.error(
                    "World Severance GLSL shader encountered a runtime GPU error; falling back to 2D fissure overlay.",
                    cause
            );
        }
    }
}
