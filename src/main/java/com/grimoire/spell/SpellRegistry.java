package com.grimoire.spell;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Central registry of all Grimoire spells (v0.4.1).
 * Registers all 8 E-rank basic spells (Wind Gust, Rift Slash, Flash Step, Vital Breath,
 * Stone Aegis, Frost Ring, Ember Sigil, Thunder Lance) plus the forbidden World Severance.
 */
public final class SpellRegistry {
    private static final Map<ResourceLocation, Spell> SPELLS = new LinkedHashMap<>();

    public static final WindGustSpell WIND_GUST = new WindGustSpell();
    public static final RiftSlashSpell RIFT_SLASH = new RiftSlashSpell();
    public static final FlashStepSpell FLASH_STEP = new FlashStepSpell();
    public static final VitalBreathSpell VITAL_BREATH = new VitalBreathSpell();
    public static final StoneAegisSpell STONE_AEGIS = new StoneAegisSpell();
    public static final FrostRingSpell FROST_RING = new FrostRingSpell();
    public static final EmberSigilSpell EMBER_SIGIL = new EmberSigilSpell();
    public static final ThunderLanceSpell THUNDER_LANCE = new ThunderLanceSpell();
    public static final RiftFaultSpell RIFT_FAULT = new RiftFaultSpell();
    public static final GravityAnchorSpell GRAVITY_ANCHOR = new GravityAnchorSpell();
    public static final CrystalBastionSpell CRYSTAL_BASTION = new CrystalBastionSpell();
    public static final WorldSeveranceSpell WORLD_SEVERANCE = new WorldSeveranceSpell();

    static {
        register(WIND_GUST);
        register(RIFT_SLASH);
        register(FLASH_STEP);
        register(VITAL_BREATH);
        register(STONE_AEGIS);
        register(FROST_RING);
        register(EMBER_SIGIL);
        register(THUNDER_LANCE);
        register(RIFT_FAULT);
        register(GRAVITY_ANCHOR);
        register(CRYSTAL_BASTION);
        register(WORLD_SEVERANCE);
    }

    private SpellRegistry() {}

    public static void register(Spell spell) {
        SPELLS.put(spell.getId(), spell);
    }

    public static Optional<Spell> get(ResourceLocation id) {
        return Optional.ofNullable(SPELLS.get(id));
    }

    public static Spell getDefaultSpell() {
        return WIND_GUST;
    }

    public static Map<ResourceLocation, Spell> getAll() {
        return Collections.unmodifiableMap(SPELLS);
    }

    public static List<Spell> getOrderedList() {
        return new ArrayList<>(SPELLS.values());
    }
}
