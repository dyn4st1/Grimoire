package com.grimoire.client;

import com.grimoire.hunter.HunterProfile;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side mirror of the local player's HunterProfile and smooth per-spell cooldown timers.
 */
public final class ClientHunterData {
    private static HunterProfile profile = createFallbackProfile();
    private static final Map<ResourceLocation, Long> COOLDOWN_END_NANOS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Float> COOLDOWN_TOTAL_SECONDS = new ConcurrentHashMap<>();

    private ClientHunterData() {}

    private static HunterProfile createFallbackProfile() {
        HunterProfile p = new HunterProfile();
        p.initializeNewHunter();
        return p;
    }

    public static void updateProfile(HunterProfile synced) {
        if (synced != null) {
            profile = synced;
        }
    }

    public static HunterProfile getProfile() {
        return profile;
    }

    public static void reset() {
        profile = createFallbackProfile();
        COOLDOWN_END_NANOS.clear();
        COOLDOWN_TOTAL_SECONDS.clear();
    }

    @Nullable
    public static ResourceLocation getSelectedSpellId() {
        return profile.getSelectedSpellId();
    }

    @Nullable
    public static Spell getSelectedSpell() {
        ResourceLocation id = getSelectedSpellId();
        return id != null ? SpellRegistry.get(id).orElse(null) : null;
    }

    public static void setSpellCooldown(ResourceLocation spellId, int cooldownTicks) {
        if (spellId == null) return;
        if (cooldownTicks <= 0) {
            COOLDOWN_END_NANOS.remove(spellId);
            COOLDOWN_TOTAL_SECONDS.remove(spellId);
            return;
        }
        float totalSec = cooldownTicks / 20.0F;
        COOLDOWN_TOTAL_SECONDS.put(spellId, totalSec);
        COOLDOWN_END_NANOS.put(spellId, System.nanoTime() + (long) (totalSec * 1.0e9));
    }

    public static float getCooldownRemainingSeconds(@Nullable ResourceLocation spellId) {
        Minecraft mc = Minecraft.getInstance();
        if (spellId == null || (mc.player != null && mc.player.isCreative())) {
            return 0.0F;
        }
        Long end = COOLDOWN_END_NANOS.get(spellId);
        if (end == null) return 0.0F;
        long rem = end - System.nanoTime();
        if (rem <= 0L) {
            COOLDOWN_END_NANOS.remove(spellId);
            COOLDOWN_TOTAL_SECONDS.remove(spellId);
            return 0.0F;
        }
        return (float) (rem * 1.0e-9);
    }

    public static float getCooldownFraction(@Nullable ResourceLocation spellId) {
        float rem = getCooldownRemainingSeconds(spellId);
        if (rem <= 0.0F) return 0.0F;
        float total = COOLDOWN_TOTAL_SECONDS.getOrDefault(spellId, 1.0F);
        return Math.max(0.0F, Math.min(1.0F, rem / Math.max(0.1F, total)));
    }

    public static boolean isOnCooldown(@Nullable ResourceLocation spellId) {
        return getCooldownRemainingSeconds(spellId) > 0.01F;
    }
}
