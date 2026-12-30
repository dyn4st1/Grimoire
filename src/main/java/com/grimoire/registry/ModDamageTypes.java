package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Custom spatial magic DamageTypes for World Severance.
 *
 * - WORLD_SEVERANCE_EXECUTION: true spatial execution damage type (v0.3.0 default),
 *   tagged to bypass armor, enchantments, resistance/effects, hurt cooldown, shields,
 *   boss invulnerability phases, guardian thorns, and always hurt Ender Dragons.
 * - WORLD_SEVERANCE_PIERCING / WORLD_SEVERANCE: retained for optional non-execution fallback mode.
 */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> WORLD_SEVERANCE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("world_severance")
    );

    public static final ResourceKey<DamageType> WORLD_SEVERANCE_PIERCING = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("world_severance_piercing")
    );

    public static final ResourceKey<DamageType> WORLD_SEVERANCE_EXECUTION = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("world_severance_execution")
    );

    public static final ResourceKey<DamageType> WIND_GUST = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("wind_gust")
    );

    public static final ResourceKey<DamageType> RIFT_SLASH = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("rift_slash")
    );

    public static final ResourceKey<DamageType> FROST_RING = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("frost_ring")
    );

    public static final ResourceKey<DamageType> EMBER_SIGIL = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("ember_sigil")
    );

    public static final ResourceKey<DamageType> THUNDER_LANCE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            GrimoireMod.id("thunder_lance")
    );

    private ModDamageTypes() {}

    public static DamageSource createExecutionSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, WORLD_SEVERANCE_EXECUTION);
    }

    public static DamageSource createSeveranceSource(Level level, @Nullable Entity caster, boolean armorBypass) {
        return resolveSource(level, caster, armorBypass ? WORLD_SEVERANCE_PIERCING : WORLD_SEVERANCE);
    }

    public static DamageSource createWindGustSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, WIND_GUST);
    }

    public static DamageSource createRiftSlashSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, RIFT_SLASH);
    }

    public static DamageSource createFrostRingSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, FROST_RING);
    }

    public static DamageSource createEmberSigilSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, EMBER_SIGIL);
    }

    public static DamageSource createThunderLanceSource(Level level, @Nullable Entity caster) {
        return resolveSource(level, caster, THUNDER_LANCE);
    }

    private static DamageSource resolveSource(Level level, @Nullable Entity caster, ResourceKey<DamageType> key) {
        RegistryAccess registries = level.registryAccess();
        var holderOpt = registries.registryOrThrow(Registries.DAMAGE_TYPE).getHolder(key);
        if (holderOpt.isPresent()) {
            return new DamageSource(holderOpt.get(), caster);
        }
        return level.damageSources().genericKill();
    }
}
