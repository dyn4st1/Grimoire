package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Basic Spell: Thunder Lance (雷矢) — High-velocity linear piercing lightning bolt (v0.4.1).
 *
 * - Attribute: LIGHTNING | Type: CHANTED (0.8s = 16t)
 * - Default: ~20m reach, 8.0 base damage, pierces up to 3 enemies, 5.0s (100t) CD.
 * - Strictly stops at the first solid wall (never penetrates solid blocks!).
 * - Unlocks on first clear of Shattered Sky (破碎天境).
 */
public final class ThunderLanceSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("thunder_lance");

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"雷霆汇聚，", "贯穿虚空。"},
            new String[]{"雷霆よ集い、", "虚空を貫け。"},
            new String[]{"Thunder converges,", "pierce the void."}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.thunder_lance",
            "spell.grimoire.thunder_lance.desc",
            "spell.grimoire.unlock.shattered_sky",
            MagicAttribute.LIGHTNING,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::thunderLanceChantTicks,
            () -> 120,
            ServerConfig::thunderLanceCooldownTicks,
            ServerConfig::thunderLanceDamage,
            ServerConfig::thunderLanceRange,
            false,
            false,
            0.25,
            ResourceCost.ZERO,
            HunterRank.E,
            0xFFE66D,
            INCANTATION
    );

    @Override
    public SpellDefinition getDefinition() {
        return DEFINITION;
    }

    @Override
    public void executeServer(
            ServerPlayer caster,
            int castId,
            float lockedYaw,
            float lockedPitch,
            SeveranceAngle angle,
            int clientViewDistanceChunks
    ) {
        ServerLevel level = caster.serverLevel();
        Vec3 origin = caster.getEyePosition().add(0.0, -0.08, 0.0);
        Vec3 dir = SpellOcclusionHelper.lookVector(lockedYaw, lockedPitch);
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double maxRange = ServerConfig.thunderLanceRange();
        float damage = SpellMasteryRules.resolveScaledDamage(ID, ServerConfig.thunderLanceDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.LIGHTNING);
        int maxPierce = SpellMasteryRules.resolveScaledPierce(ID, ServerConfig.thunderLanceMaxPierce(), lv);

        // Strictly compute wall stop distance so lightning NEVER passes through solid walls!
        double stopDist = SpellOcclusionHelper.computeSolidStopDistance(level, origin, dir, maxRange, caster);
        Vec3 endPos = origin.add(dir.scale(stopDist));

        // Gather all eligible entities along the unobstructed ray up to stopDist, ordered near -> far
        AABB rayBox = new AABB(origin, endPos).inflate(1.1);
        List<Entity> candidates = level.getEntities(caster, rayBox, e -> e.isAlive() && !e.isSpectator());
        record HitEntry(LivingEntity entity, double dist) {}
        List<HitEntry> hits = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();

        for (Entity cand : candidates) {
            Entity root = (cand instanceof PartEntity<?> part && part.getParent() != null) ? part.getParent() : cand;
            if (!(root instanceof LivingEntity living) || !living.isAlive() || living.isDeadOrDying()) continue;
            if (living.getUUID().equals(caster.getUUID()) || seen.contains(living.getUUID())) continue;
            if (!EntityDamageHandler.isTargetEligible(living, caster)) continue;

            AABB box = cand.getBoundingBox().inflate(0.45);
            var hitOpt = box.clip(origin, endPos);
            if (hitOpt.isPresent()) {
                double d = origin.distanceTo(hitOpt.get());
                if (d <= stopDist + 0.15) {
                    seen.add(living.getUUID());
                    hits.add(new HitEntry(living, d));
                }
            }
        }

        hits.sort(Comparator.comparingDouble(HitEntry::dist));
        DamageSource source = ModDamageTypes.createThunderLanceSource(level, caster);
        int struck = 0;
        for (HitEntry h : hits) {
            if (struck >= maxPierce) break;
            if (damage > 0.0F) {
                h.entity().hurt(source, damage);
            }
            struck++;
        }

        NetworkHandler.sendToNearby(
                level, origin.x, origin.y, origin.z, 72.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_THUNDER_LANCE,
                        castId,
                        origin.x, origin.y, origin.z,
                        lockedYaw, lockedPitch,
                        0,
                        (float) stopDist,
                        endPos.x, endPos.y, endPos.z
                )
        );
        level.playSound(null, origin.x, origin.y, origin.z,
                ModSounds.THUNDER_LANCE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
