package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, GrimoireMod.MOD_ID);

    public static final RegistryObject<SoundEvent> BOOK_OPEN = register("book_open");
    public static final RegistryObject<SoundEvent> PAGE_TURN = register("page_turn");
    public static final RegistryObject<SoundEvent> INCANTATION = register("incantation");
    public static final RegistryObject<SoundEvent> SPATIAL_HUM = register("spatial_hum");
    public static final RegistryObject<SoundEvent> HEARTBEAT = register("heartbeat");
    public static final RegistryObject<SoundEvent> TENSION_RISE = register("tension_rise");
    public static final RegistryObject<SoundEvent> DIMENSIONAL_CUT = register("dimensional_cut");
    public static final RegistryObject<SoundEvent> SPATIAL_RUPTURE = register("spatial_rupture");
    public static final RegistryObject<SoundEvent> DISTANT_COLLAPSE = register("distant_collapse");
    public static final RegistryObject<SoundEvent> BOOK_CLOSE = register("book_close");
    public static final RegistryObject<SoundEvent> WIND_GUST = register("wind_gust");
    public static final RegistryObject<SoundEvent> RIFT_CHARGE = register("rift_charge");
    public static final RegistryObject<SoundEvent> RIFT_SLASH = register("rift_slash");
    public static final RegistryObject<SoundEvent> PROMOTION_CHIME = register("promotion_chime");
    public static final RegistryObject<SoundEvent> FLASH_STEP = register("flash_step");
    public static final RegistryObject<SoundEvent> VITAL_BREATH = register("vital_breath");
    public static final RegistryObject<SoundEvent> STONE_AEGIS = register("stone_aegis");
    public static final RegistryObject<SoundEvent> FROST_RING = register("frost_ring");
    public static final RegistryObject<SoundEvent> EMBER_SIGIL = register("ember_sigil");
    public static final RegistryObject<SoundEvent> THUNDER_LANCE = register("thunder_lance");
    public static final RegistryObject<SoundEvent> BOSS_WARNING = register("boss_warning");

    // Original Japanese Chanting Voiceovers (v0.5.0 Stage E)
    public static final RegistryObject<SoundEvent> VOICE_RIFT_SLASH = register("voice_rift_slash");
    public static final RegistryObject<SoundEvent> VOICE_VITAL_BREATH = register("voice_vital_breath");
    public static final RegistryObject<SoundEvent> VOICE_FROST_RING = register("voice_frost_ring");
    public static final RegistryObject<SoundEvent> VOICE_EMBER_SIGIL = register("voice_ember_sigil");
    public static final RegistryObject<SoundEvent> VOICE_THUNDER_LANCE = register("voice_thunder_lance");
    public static final RegistryObject<SoundEvent> VOICE_RIFT_FAULT = register("voice_rift_fault");
    public static final RegistryObject<SoundEvent> VOICE_GRAVITY_ANCHOR = register("voice_gravity_anchor");
    public static final RegistryObject<SoundEvent> VOICE_CRYSTAL_BASTION = register("voice_crystal_bastion");
    public static final RegistryObject<SoundEvent> VOICE_WORLD_SEVERANCE = register("voice_world_severance");

    private ModSounds() {}

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = GrimoireMod.id(name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }
}
