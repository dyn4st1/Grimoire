package com.grimoire.spell;

import com.grimoire.hunter.HunterProfile;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Spell evolution roadmap data displayed in the Grimoire Spell Codex (v0.5.0).
 * Clearly distinguishes implemented spells from future roadmap previews ("尚未实装 / Not Implemented").
 */
public final class SpellEvolutionRegistry {
    public record EvolutionNode(
            String tierLabel,
            @Nullable ResourceLocation implementedSpellId,
            String nameKey,
            boolean implemented
    ) {}

    private static final List<EvolutionNode> SPACE_LINE = List.of(
            new EvolutionNode("E", HunterProfile.RIFT_SLASH_ID, "spell.grimoire.rift_slash", true),
            new EvolutionNode("D", HunterProfile.RIFT_FAULT_ID, "spell.grimoire.rift_fault", true),
            new EvolutionNode("C–B", null, "spell.grimoire.preview.void_fissure", false),
            new EvolutionNode("A–S", null, "spell.grimoire.preview.spatial_collapse", false),
            new EvolutionNode("神性", HunterProfile.WORLD_SEVERANCE_ID, "spell.grimoire.world_severance", true)
    );

    private static final List<EvolutionNode> EARTH_LINE = List.of(
            new EvolutionNode("E", HunterProfile.STONE_AEGIS_ID, "spell.grimoire.stone_aegis", true),
            new EvolutionNode("D", HunterProfile.CRYSTAL_BASTION_ID, "spell.grimoire.crystal_bastion", true),
            new EvolutionNode("C–B", null, "spell.grimoire.preview.monolith_aegis", false)
    );

    private static final List<EvolutionNode> GRAVITY_LINE = List.of(
            new EvolutionNode("D", HunterProfile.GRAVITY_ANCHOR_ID, "spell.grimoire.gravity_anchor", true),
            new EvolutionNode("C–B", null, "spell.grimoire.preview.gravity_singularity", false)
    );

    private static final List<EvolutionNode> WIND_LINE = List.of(
            new EvolutionNode("E", HunterProfile.WIND_GUST_ID, "spell.grimoire.wind_gust", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.tempest_surge", false)
    );

    private static final List<EvolutionNode> MOBILITY_LINE = List.of(
            new EvolutionNode("E", HunterProfile.FLASH_STEP_ID, "spell.grimoire.flash_step", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.phase_blink", false)
    );

    private static final List<EvolutionNode> LIFE_LINE = List.of(
            new EvolutionNode("E", HunterProfile.VITAL_BREATH_ID, "spell.grimoire.vital_breath", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.bloom_sanctuary", false)
    );

    private static final List<EvolutionNode> WATER_LINE = List.of(
            new EvolutionNode("E", HunterProfile.FROST_RING_ID, "spell.grimoire.frost_ring", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.glacial_domain", false)
    );

    private static final List<EvolutionNode> FIRE_LINE = List.of(
            new EvolutionNode("E", HunterProfile.EMBER_SIGIL_ID, "spell.grimoire.ember_sigil", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.solar_brand", false)
    );

    private static final List<EvolutionNode> LIGHTNING_LINE = List.of(
            new EvolutionNode("E", HunterProfile.THUNDER_LANCE_ID, "spell.grimoire.thunder_lance", true),
            new EvolutionNode("D–C", null, "spell.grimoire.preview.storm_judgment", false)
    );

    private static final Map<ResourceLocation, List<EvolutionNode>> BY_SPELL = Map.ofEntries(
            Map.entry(HunterProfile.RIFT_SLASH_ID, SPACE_LINE),
            Map.entry(HunterProfile.RIFT_FAULT_ID, SPACE_LINE),
            Map.entry(HunterProfile.WORLD_SEVERANCE_ID, SPACE_LINE),
            Map.entry(HunterProfile.STONE_AEGIS_ID, EARTH_LINE),
            Map.entry(HunterProfile.CRYSTAL_BASTION_ID, EARTH_LINE),
            Map.entry(HunterProfile.GRAVITY_ANCHOR_ID, GRAVITY_LINE),
            Map.entry(HunterProfile.WIND_GUST_ID, WIND_LINE),
            Map.entry(HunterProfile.FLASH_STEP_ID, MOBILITY_LINE),
            Map.entry(HunterProfile.VITAL_BREATH_ID, LIFE_LINE),
            Map.entry(HunterProfile.FROST_RING_ID, WATER_LINE),
            Map.entry(HunterProfile.EMBER_SIGIL_ID, FIRE_LINE),
            Map.entry(HunterProfile.THUNDER_LANCE_ID, LIGHTNING_LINE)
    );

    private SpellEvolutionRegistry() {}

    public static List<EvolutionNode> getEvolutionChain(ResourceLocation spellId) {
        return BY_SPELL.getOrDefault(spellId, List.of());
    }
}
