package com.grimoire.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Client-side visual, post-processing, camera, incantation language, and audio ducking preferences (v0.3.0).
 */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.EnumValue<IncantationLanguage> INCANTATION_LANGUAGE;
    public static final ForgeConfigSpec.DoubleValue EFFECT_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue FLASH_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue ENABLE_AUDIO_DUCKING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SCREEN_DISPLACEMENT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_POST_PROCESSING;
    public static final ForgeConfigSpec.BooleanValue SHOW_INCANTATION_SUBTITLES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_CHANT_VOICE;
    public static final ForgeConfigSpec.DoubleValue CHANT_VOICE_VOLUME;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Client visual, post-processing, incantation language, camera, and audio preferences (v0.3.0)").push("presentation");
        INCANTATION_LANGUAGE = builder
                .comment("Incantation verse language displayed above the Tome HUD, independent of Minecraft game language. Options: ZH, JA, EN. Default: ZH")
                .defineEnum("incantationLanguage", IncantationLanguage.ZH);
        EFFECT_INTENSITY = builder
                .comment("Overall intensity multiplier for shader dimming, geometric lines, refraction, and fissure glow (0.0 - 1.5). Default: 1.0")
                .defineInRange("effectIntensity", 1.0, 0.0, 1.5);
        FLASH_INTENSITY = builder
                .comment("Bounded brief exposure flash multiplier at the instant of release (0.0 disables flash). Default: 1.0")
                .defineInRange("flashIntensity", 1.0, 0.0, 1.0);
        CAMERA_SHAKE_INTENSITY = builder
                .comment("Camera impact recoil strength at release (0.0 disables camera shake). Default: 1.0")
                .defineInRange("cameraShakeIntensity", 1.0, 0.0, 1.5);
        ENABLE_AUDIO_DUCKING = builder
                .comment("Temporarily attenuate world ambient sounds during chanting without modifying persistent Minecraft volume options. Default: true")
                .define("enableAudioDucking", true);
        ENABLE_SCREEN_DISPLACEMENT = builder
                .comment("Enable spatial fault displacement splitting the screen along the fissure on release. Default: true")
                .define("enableScreenDisplacement", true);
        ENABLE_POST_PROCESSING = builder
                .comment("Enable GLSL post-processing shader (disable to use lightweight 2D geometric & fissure fallback). Default: true")
                .define("enablePostProcessing", true);
        SHOW_INCANTATION_SUBTITLES = builder
                .comment("Display four-line incantation subtitles above the bottom-left Tome HUD during chanting. Default: true")
                .define("showIncantationSubtitles", true);
        ENABLE_CHANT_VOICE = builder
                .comment("Enable original Japanese chanting voiceovers synced to spell incantation progress. Default: true")
                .define("enableChantVoice", true);
        CHANT_VOICE_VOLUME = builder
                .comment("Independent volume multiplier for Japanese spell chanting voiceovers (0.0 - 1.5). Default: 0.95")
                .defineInRange("chantVoiceVolume", 0.95, 0.0, 1.5);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientConfig() {}

    public static IncantationLanguage incantationLanguage() {
        return SPEC.isLoaded() ? INCANTATION_LANGUAGE.get() : IncantationLanguage.ZH;
    }

    public static float effectIntensity() { return SPEC.isLoaded() ? EFFECT_INTENSITY.get().floatValue() : 1.0F; }
    public static float flashIntensity() { return SPEC.isLoaded() ? FLASH_INTENSITY.get().floatValue() : 1.0F; }
    public static float cameraShakeIntensity() { return SPEC.isLoaded() ? CAMERA_SHAKE_INTENSITY.get().floatValue() : 1.0F; }
    public static boolean enableAudioDucking() { return !SPEC.isLoaded() || ENABLE_AUDIO_DUCKING.get(); }
    public static boolean enableScreenDisplacement() { return !SPEC.isLoaded() || ENABLE_SCREEN_DISPLACEMENT.get(); }
    public static boolean enablePostProcessing() { return !SPEC.isLoaded() || ENABLE_POST_PROCESSING.get(); }
    public static boolean showIncantationSubtitles() { return !SPEC.isLoaded() || SHOW_INCANTATION_SUBTITLES.get(); }
    public static boolean enableChantVoice() { return !SPEC.isLoaded() || ENABLE_CHANT_VOICE.get(); }
    public static float chantVoiceVolume() { return SPEC.isLoaded() ? CHANT_VOICE_VOLUME.get().floatValue() : 0.95F; }
}
