package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModBlockTags;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import com.grimoire.world.SeveranceGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 * D-Rank Space Spell: Rift Fault (裂空·断层) — Evolved spatial fracture beam (v0.5.0).
 *
 * - Attribute: SPACE | Type: CHANTED | Rank D | Evolved from Rift Slash (Lv.3+)
 * - Default: 36t (1.8s) chant, 18.0 dmg, 18m range, pierces up to 3 targets, 120t (6.0s) cooldown.
 * - Broader & steadier spatial fracture line than Rift Slash; respects solid walls (stops at architecture)
 *   and is strictly NOT World Severance (no world slicing, no execution!).
 */
public final class RiftFaultSpell implements Spell {
    public static final ResourceLocation ID = HunterProfile.RIFT_FAULT_ID;
    private static final double FAULT_SPAN = 5.4;
    private static final double FAULT_THICKNESS = 1.75;

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"境界崩解，", "刻下断层！"},
            new String[]{"境界よ、崩れ。", "断層を刻め。"},
            new String[]{"Boundaries shatter—", "carve the fault!"}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.rift_fault",
            "spell.grimoire.rift_fault.desc",
            "spell.grimoire.unlock.research_rift_fault",
            MagicAttribute.SPACE,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::riftFaultChantTicks,
            () -> 120,
            ServerConfig::riftFaultCooldownTicks,
            ServerConfig::riftFaultDamage,
            ServerConfig::riftFaultRange,
            true,
            false,
            0.35,
            ResourceCost.ZERO,
            HunterRank.D,
            0xC8DCFF,
            INCANTATION
    );

    @Override
    public SpellDefinition getDefinition() { return DEFINITION; }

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
        Vec3 origin = caster.getEyePosition();
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double maxRange = SpellMasteryRules.resolveScaledRange(ID, DEFINITION.resolveRange(), lv);
        float damage = SpellMasteryRules.resolveScaledDamage(ID, DEFINITION.resolveDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.SPACE);
        int maxPierce = SpellMasteryRules.resolveScaledPierce(ID, ServerConfig.riftFaultMaxPierce(), lv);

        SeveranceGeometry fullGeo = new SeveranceGeometry(
                origin, lockedYaw, lockedPitch,
                angle != null ? angle : SeveranceAngle.DEFAULT,
                1.0, maxRange, FAULT_SPAN, FAULT_THICKNESS
        );

        // Respect solid wall occlusion along forward ray
        Vec3 forward = fullGeo.getForward();
        double effectiveRange = computeSolidWallStop(level, origin, forward, maxRange);

        SeveranceGeometry geometry = new SeveranceGeometry(
                origin, lockedYaw, lockedPitch,
                angle != null ? angle : SeveranceAngle.DEFAULT,
                1.0, effectiveRange, FAULT_SPAN, FAULT_THICKNESS
        );

        AABB broadBox = geometry.getBroadPhaseAABB();
        List<Entity> candidates = level.getEntities((Entity) null, broadBox, e -> e.isAlive() && !e.isSpectator());
        candidates.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(origin)));

        DamageSource source = ModDamageTypes.createRiftSlashSource(level, caster);
        Set<UUID> hitRoots = new HashSet<>();
        int hitCount = 0;

        for (Entity candidate : candidates) {
            if (hitCount >= maxPierce) break;
            if (!geometry.intersectsAABB(candidate.getBoundingBox())) continue;
            LivingEntity target = resolveLiving(candidate);
            if (target == null || !EntityDamageHandler.isTargetEligible(target, caster)) continue;
            if (!hitRoots.add(target.getUUID())) continue;

            // Extra per-target solid line-of-sight wall check
            Vec3 tCenter = target.getBoundingBox().getCenter();
            double distToTarget = origin.distanceTo(tCenter);
            if (distToTarget > effectiveRange + 1.2) continue;

            target.invulnerableTime = 0;
            target.hurt(source, damage);
            hitCount++;
        }

        // Trim fragile foliage along the fault (never breaks solid blocks or dungeon walls!)
        trimFragileFoliage(level, origin, forward, effectiveRange);

        SeveranceAngle effAngle = angle != null ? angle : SeveranceAngle.DEFAULT;
        NetworkHandler.sendToNearby(
                level, origin.x, origin.y, origin.z, 64.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_FAULT,
                        castId,
                        origin.x, origin.y, origin.z,
                        lockedYaw, lockedPitch,
                        effAngle.getId(),
                        (float) effectiveRange,
                        origin.x + forward.x * effectiveRange,
                        origin.y + forward.y * effectiveRange,
                        origin.z + forward.z * effectiveRange
                )
        );
        level.playSound(null, origin.x, origin.y, origin.z,
                ModSounds.DIMENSIONAL_CUT.get(), SoundSource.PLAYERS, 0.92F, 1.12F);
        level.playSound(null, origin.x, origin.y, origin.z,
                ModSounds.SPATIAL_RUPTURE.get(), SoundSource.PLAYERS, 0.65F, 1.30F);
    }

    private static double computeSolidWallStop(ServerLevel level, Vec3 origin, Vec3 forward, double maxDist) {
        double step = 0.45;
        for (double d = 1.0; d <= maxDist; d += step) {
            BlockPos bp = BlockPos.containing(origin.x + forward.x * d, origin.y + forward.y * d, origin.z + forward.z * d);
            BlockState st = level.getBlockState(bp);
            if (!st.isAir() && !isFragile(st) && !st.getCollisionShape(level, bp).isEmpty()) {
                return Math.max(1.2, d);
            }
        }
        return maxDist;
    }

    private static void trimFragileFoliage(ServerLevel level, Vec3 origin, Vec3 forward, double range) {
        int cut = 0;
        for (double d = 1.5; d <= range && cut < 48; d += 0.9) {
            BlockPos bp = BlockPos.containing(origin.x + forward.x * d, origin.y + forward.y * d, origin.z + forward.z * d);
            BlockState st = level.getBlockState(bp);
            if (isFragile(st) && !st.is(ModBlockTags.SEVERANCE_PROTECTED)) {
                level.destroyBlock(bp, false);
                cut++;
            }
        }
    }

    private static boolean isFragile(BlockState st) {
        return st.is(BlockTags.LEAVES) || st.is(Blocks.COBWEB) || st.is(Blocks.VINE)
                || st.is(Blocks.GRASS) || st.is(Blocks.TALL_GRASS) || st.is(Blocks.FERN);
    }

    private static LivingEntity resolveLiving(Entity e) {
        if (e instanceof LivingEntity living) return living;
        if (e instanceof PartEntity<?> part && part.getParent() instanceof LivingEntity parent) return parent;
        return null;
    }
}
