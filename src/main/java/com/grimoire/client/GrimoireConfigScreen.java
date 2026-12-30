package com.grimoire.client;

import com.grimoire.config.ClientConfig;
import com.grimoire.config.IncantationLanguage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * In-game configuration screen accessible via Mods -> Grimoire -> Config (or optional keybind).
 * Allows switching incantation language (ZH / JA / EN) independently of Minecraft's game language
 * with a live 4-line verse preview, plus toggling visual, shader, displacement, and audio preferences.
 */
public final class GrimoireConfigScreen extends Screen {
    private static final double[] EFFECT_STEPS = {0.5, 0.75, 1.0, 1.25, 1.5};
    private static final double[] FLASH_STEPS = {0.0, 0.5, 1.0};
    private static final double[] SHAKE_STEPS = {0.0, 0.5, 1.0, 1.5};
    private static final double[] VOICE_VOL_STEPS = {0.0, 0.5, 0.75, 0.95, 1.25};

    private final Screen parent;

    public GrimoireConfigScreen(Screen parent) {
        super(Component.translatable("grimoire.config.title"));
        this.parent = parent;
    }

    public static void registerFactory(FMLJavaModLoadingContext context) {
        context.registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new GrimoireConfigScreen(parent))
        );
    }

    @Override
    protected void init() {
        int colW = 152;
        int gap = 8;
        int leftX = this.width / 2 - colW - gap / 2;
        int rightX = this.width / 2 + gap / 2;
        int y = 40;
        int rowH = 24;

        // Row 1 (full-width): Trilingual Incantation Language selector
        addRenderableWidget(Button.builder(languageButtonLabel(), btn -> {
            IncantationLanguage next = ClientConfig.incantationLanguage().next();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.INCANTATION_LANGUAGE.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(languageButtonLabel());
        }).bounds(leftX, y, colW * 2 + gap, 20).build());
        y += rowH + 2;

        // Row 2: Subtitles & Post-processing
        addRenderableWidget(Button.builder(toggleLabel("grimoire.config.subtitles", ClientConfig.showIncantationSubtitles()), btn -> {
            boolean next = !ClientConfig.showIncantationSubtitles();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.SHOW_INCANTATION_SUBTITLES.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(toggleLabel("grimoire.config.subtitles", next));
        }).bounds(leftX, y, colW, 20).build());

        addRenderableWidget(Button.builder(toggleLabel("grimoire.config.post_processing", ClientConfig.enablePostProcessing()), btn -> {
            boolean next = !ClientConfig.enablePostProcessing();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.ENABLE_POST_PROCESSING.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(toggleLabel("grimoire.config.post_processing", next));
        }).bounds(rightX, y, colW, 20).build());
        y += rowH;

        // Row 3: Screen Displacement & Audio Ducking
        addRenderableWidget(Button.builder(toggleLabel("grimoire.config.displacement", ClientConfig.enableScreenDisplacement()), btn -> {
            boolean next = !ClientConfig.enableScreenDisplacement();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.ENABLE_SCREEN_DISPLACEMENT.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(toggleLabel("grimoire.config.displacement", next));
        }).bounds(leftX, y, colW, 20).build());

        addRenderableWidget(Button.builder(toggleLabel("grimoire.config.audio_ducking", ClientConfig.enableAudioDucking()), btn -> {
            boolean next = !ClientConfig.enableAudioDucking();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.ENABLE_AUDIO_DUCKING.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(toggleLabel("grimoire.config.audio_ducking", next));
        }).bounds(rightX, y, colW, 20).build());
        y += rowH;

        // Row 4: Effect Intensity & Flash Intensity
        addRenderableWidget(Button.builder(stepLabel("grimoire.config.effect_intensity", ClientConfig.effectIntensity()), btn -> {
            double next = nextStep(EFFECT_STEPS, ClientConfig.effectIntensity());
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.EFFECT_INTENSITY.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(stepLabel("grimoire.config.effect_intensity", (float) next));
        }).bounds(leftX, y, colW, 20).build());

        addRenderableWidget(Button.builder(stepLabel("grimoire.config.flash_intensity", ClientConfig.flashIntensity()), btn -> {
            double next = nextStep(FLASH_STEPS, ClientConfig.flashIntensity());
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.FLASH_INTENSITY.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(stepLabel("grimoire.config.flash_intensity", (float) next));
        }).bounds(rightX, y, colW, 20).build());
        y += rowH;

        // Row 5: Japanese Chant Voice Toggle & Independent Voice Volume (v0.5.0 Stage E)
        addRenderableWidget(Button.builder(toggleLabel("grimoire.config.chant_voice", ClientConfig.enableChantVoice()), btn -> {
            boolean next = !ClientConfig.enableChantVoice();
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.ENABLE_CHANT_VOICE.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(toggleLabel("grimoire.config.chant_voice", next));
        }).bounds(leftX, y, colW, 20).build());

        addRenderableWidget(Button.builder(stepLabel("grimoire.config.chant_voice_volume", ClientConfig.chantVoiceVolume()), btn -> {
            double next = nextStep(VOICE_VOL_STEPS, ClientConfig.chantVoiceVolume());
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.CHANT_VOICE_VOLUME.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(stepLabel("grimoire.config.chant_voice_volume", (float) next));
        }).bounds(rightX, y, colW, 20).build());
        y += rowH;

        // Row 6: Camera Recoil Intensity
        addRenderableWidget(Button.builder(stepLabel("grimoire.config.camera_shake", ClientConfig.cameraShakeIntensity()), btn -> {
            double next = nextStep(SHAKE_STEPS, ClientConfig.cameraShakeIntensity());
            if (ClientConfig.SPEC.isLoaded()) {
                ClientConfig.CAMERA_SHAKE_INTENSITY.set(next);
                ClientConfig.SPEC.save();
            }
            btn.setMessage(stepLabel("grimoire.config.camera_shake", (float) next));
        }).bounds(leftX, y, colW * 2 + gap, 20).build());

        // Done button
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderBackground(gui);
        gui.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xE6F1FF);

        // Live preview box of the selected trilingual incantation verses
        int boxW = 312;
        int boxX = this.width / 2 - boxW / 2;
        int boxY = 192;
        int boxH = 56;
        if (boxY + boxH < this.height - 34) {
            gui.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0x660B101B);
            gui.fill(boxX, boxY, boxX + 2, boxY + boxH, 0xFF9AC5F4);
            IncantationLanguage lang = ClientConfig.incantationLanguage();
            String[] lines = lang.getLines();
            for (int i = 0; i < lines.length; i++) {
                int color = i == 3 ? 0xFFF3D59B : 0xFFD9E9FF;
                gui.drawString(this.font, lines[i], boxX + 12, boxY + 8 + i * 12, color, true);
            }
        }

        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (ClientConfig.SPEC.isLoaded()) {
            ClientConfig.SPEC.save();
        }
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private static Component languageButtonLabel() {
        IncantationLanguage lang = ClientConfig.incantationLanguage();
        return Component.translatable("grimoire.config.incantation_language", lang.getNativeLabel());
    }

    private static Component toggleLabel(String key, boolean enabled) {
        return Component.translatable(key, enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    private static Component stepLabel(String key, float value) {
        return Component.translatable(key, String.format("%.2fx", value));
    }

    private static double nextStep(double[] steps, double current) {
        for (int i = 0; i < steps.length; i++) {
            if (current < steps[i] - 0.01) {
                return steps[i];
            }
        }
        return steps[0];
    }
}
