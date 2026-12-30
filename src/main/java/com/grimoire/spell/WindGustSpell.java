package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Starter Spell 1: Wind Gust (引风) — Instant frontal air-pressure shockwave.
 *
 * - Attribute: WIND | Type: INSTANT | Default: 4 damage, 2.0s (40t) cooldown, 5.5-block cone
 * - Deals wind magic damage and clean knockback to entities in frontal fan
 * - Pushes dropped item entities forward cleanly
 * - Extinguishes ordinary fires and lit campfires inside the blast cone
 * - Never destroys dungeon structures or solid blocks
 */
public final class WindGustSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("wind_gust");
    private static final double CONE_COS_THRESHOLD = Math.cos(Math.toRadians(42.0));

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.wind_gust",
            "spell.grimoire.wind_gust.desc",
            "spell.grimoire.unlock.starter",
            MagicAttribute.WIND,
            CastType.INSTANT,
            InstantBehavior.BLOCK_DURING_CHANT,
            () -> 0,
            () -> 20,
            ServerConfig::windGustCooldownTicks,
            ServerConfig::windGustDamage,
            ServerConfig::windGustRange,
            false,
            false,
            0.0,
            ResourceCost.ZERO,
            HunterRank.E,
            0x7FE8D8,
            SpellIncantation.NONE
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
        Vec3 origin = caster.getEyePosition();
        Vec3 forward = lookVector(lockedYaw, lockedPitch);
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double range = SpellMasteryRules.resolveScaledRange(ID, DEFINITION.resolveRange(), lv);
        float damage = SpellMasteryRules.resolveScaledDamage(ID, DEFINITION.resolveDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.WIND);

        // 1. Affect living entities & dropped items in frontal fan cone
        AABB searchBox = new AABB(origin, origin.add(forward.scale(range))).inflate(range * 0.78);
        List<Entity> candidates = level.getEntities(caster, searchBox, e -> e.isAlive() && !e.isSpectator());
        DamageSource source = ModDamageTypes.createWindGustSource(level, caster);
        Set<UUID> hitRoots = new HashSet<>();

        for (Entity entity : candidates) {
            Vec3 targetCenter = entity.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(origin);
            double dist = toTarget.length();
            if (dist < 0.05 || dist > range + 0.85) {
                continue;
            }
            Vec3 dir = toTarget.scale(1.0 / dist);
            if (dir.dot(forward) < CONE_COS_THRESHOLD && dist > 1.75) {
                continue;
            }
            // v0.4.1 wall occlusion fix: Wind Gust cannot push or damage targets behind solid walls
            if (!SpellOcclusionHelper.hasSolidLineOfSight(level, origin, targetCenter, caster)) {
                continue;
            }

            if (entity instanceof ItemEntity item) {
                double pushScale = Mth.clamp(1.0 - dist / (range + 1.5), 0.35, 1.0) * 0.62;
                Vec3 impulse = forward.scale(pushScale).add(0.0, 0.18, 0.0);
                item.setDeltaMovement(item.getDeltaMovement().add(impulse));
                item.hurtMarked = true;
                continue;
            }

            if (entity instanceof LivingEntity living) {
                if (living.getUUID().equals(caster.getUUID()) || !hitRoots.add(living.getUUID())) {
                    continue;
                }
                if (!EntityDamageHandler.isTargetEligible(living, caster)) {
                    continue;
                }

                if (damage > 0.0F) {
                    living.hurt(source, damage);
                }
                double falloff = Mth.clamp(1.0 - (dist / (range + 2.0)) * 0.45, 0.45, 1.0);
                double knockHorizontal = 0.85 * falloff;
                double knockY = 0.28 * falloff;
                Vec3 push = new Vec3(forward.x, 0.0, forward.z);
                if (push.lengthSqr() < 1.0e-4) {
                    push = forward;
                } else {
                    push = push.normalize();
                }
                living.setDeltaMovement(
                        living.getDeltaMovement().x * 0.35 + push.x * knockHorizontal,
                        Math.max(living.getDeltaMovement().y, knockY),
                        living.getDeltaMovement().z * 0.35 + push.z * knockHorizontal
                );
                living.hurtMarked = true;
            }
        }

        // 2. Extinguish ordinary fires & lit campfires inside the frontal fan cone
        int rCeil = Mth.ceil(range);
        BlockPos centerPos = BlockPos.containing(origin);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -rCeil; dx <= rCeil; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -rCeil; dz <= rCeil; dz++) {
                    cursor.set(centerPos.getX() + dx, centerPos.getY() + dy, centerPos.getZ() + dz);
                    Vec3 bCenter = Vec3.atCenterOf(cursor);
                    Vec3 delta = bCenter.subtract(origin);
                    double dist = delta.length();
                    if (dist < 0.3 || dist > range + 0.5) continue;
                    if (delta.scale(1.0 / dist).dot(forward) < CONE_COS_THRESHOLD) continue;
                    if (!level.isLoaded(cursor)) continue;
                    if (!SpellOcclusionHelper.hasSolidLineOfSight(level, origin, bCenter, caster)) continue;

                    BlockState state = level.getBlockState(cursor);
                    if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) {
                        level.removeBlock(cursor, false);
                    } else if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
                        level.setBlock(cursor, state.setValue(CampfireBlock.LIT, false), 3);
                    }
                }
            }
        }

        // 3. Broadcast 3D translucent air-wave visuals & crisp original wind sound
        Vec3 visualEnd = origin.add(forward.scale(range));
        NetworkHandler.sendToNearby(
                level, origin.x, origin.y, origin.z, 48.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_WIND_GUST,
                        castId,
                        origin.x, origin.y - 0.12, origin.z,
                        lockedYaw, lockedPitch,
                        0,
                        (float) range,
                        visualEnd.x, visualEnd.y, visualEnd.z
                )
        );
        level.playSound(
                null,
                origin.x, origin.y, origin.z,
                ModSounds.WIND_GUST.get(),
                SoundSource.PLAYERS,
                0.95F,
                0.96F + level.random.nextFloat() * 0.08F
        );

        // 4. Advance Chapter 1 Quest 2
        HunterDataManager.completeQuest(caster, QuestId.CAST_WIND_GUST);
    }

    private static Vec3 lookVector(float yawDeg, float pitchDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch
        ).normalize();
    }
}
