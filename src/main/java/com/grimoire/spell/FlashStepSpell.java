package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Basic Spell: Flash Step (闪步) — Instant collision-swept spatial dash (v0.4.1).
 *
 * - Attribute: SPACE | Type: INSTANT (INTERRUPT_CHANT) | Default: ~5.0m dash, 4.0s (80t) CD
 * - Strictly sweeps player's bounding box in fine steps using level.noCollision() and hazard checks:
 *   NEVER passes through walls, closed dungeon gates, fences, barriers, or blinks into lava/fire/void!
 * - Unlocks automatically upon completing both starter spell tutorials (Wind Gust + Rift Slash).
 */
public final class FlashStepSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("flash_step");

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.flash_step",
            "spell.grimoire.flash_step.desc",
            "spell.grimoire.unlock.flash_step",
            MagicAttribute.SPACE,
            CastType.INSTANT,
            InstantBehavior.INTERRUPT_CHANT,
            () -> 0,
            () -> 20,
            ServerConfig::flashStepCooldownTicks,
            () -> 0.0F,
            ServerConfig::flashStepDistance,
            false,
            false,
            0.0,
            ResourceCost.ZERO,
            HunterRank.E,
            0x9BE8FF,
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
        Vec3 startPos = caster.position();
        Vec3 look = SpellOcclusionHelper.lookVector(lockedYaw, lockedPitch);
        // Horizontal-biased dash vector so slight downward pitch doesn't jam player into floor
        Vec3 dir = new Vec3(look.x, Math.max(-0.25, Math.min(0.45, look.y)), look.z);
        if (dir.lengthSqr() < 1.0e-4) {
            dir = new Vec3(-Math.sin(Math.toRadians(lockedYaw)), 0.0, Math.cos(Math.toRadians(lockedYaw)));
        }
        dir = dir.normalize();

        int lv = SpellMasteryRules.getLevel(caster, ID);
        double maxDist = SpellMasteryRules.resolveScaledRange(ID, DEFINITION.resolveRange(), lv);
        double step = 0.25;
        Vec3 bestSafe = startPos;
        AABB baseBox = caster.getBoundingBox();

        // Sweep forward incrementally: stop immediately upon hitting ANY solid wall, closed gate, or barrier!
        for (double d = step; d <= maxDist + 1.0e-4; d += step) {
            Vec3 candidate = startPos.add(dir.scale(d));
            Vec3 adjusted = tryStepUpOrClear(level, caster, baseBox, startPos, candidate);
            if (adjusted == null) {
                break; // Solid wall, fence, iron bar gate, or ceiling blocked further passage!
            }
            if (isDestinationSafe(level, adjusted)) {
                bestSafe = adjusted;
            }
        }

        double moved = startPos.distanceTo(bestSafe);
        if (moved > 0.15) {
            caster.fallDistance = 0.0F;
            caster.teleportTo(level, bestSafe.x, bestSafe.y, bestSafe.z, caster.getYRot(), caster.getXRot());
            if (caster.position().distanceToSqr(bestSafe) > 0.01) {
                caster.setPos(bestSafe.x, bestSafe.y, bestSafe.z);
            }
            caster.setDeltaMovement(dir.x * 0.18, Math.max(0.0, caster.getDeltaMovement().y * 0.2), dir.z * 0.18);
            caster.hurtMarked = true;
        }

        NetworkHandler.sendToNearby(
                level, startPos.x, startPos.y + 1.0, startPos.z, 48.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_FLASH_STEP,
                        castId,
                        startPos.x, startPos.y + 0.9, startPos.z,
                        lockedYaw, lockedPitch,
                        0,
                        (float) Math.max(1.0, moved),
                        bestSafe.x, bestSafe.y + 0.9, bestSafe.z
                )
        );
        level.playSound(null, bestSafe.x, bestSafe.y + 1.0, bestSafe.z,
                ModSounds.FLASH_STEP.get(), SoundSource.PLAYERS, 0.90F, 1.06F);
        com.grimoire.equipment.EquipmentPassiveHandler.onMobilitySpellCast(caster);
    }

    private static Vec3 tryStepUpOrClear(ServerLevel level, ServerPlayer caster, AABB baseBox, Vec3 startPos, Vec3 candidate) {
        Vec3 delta = candidate.subtract(startPos);
        // Check horizontal collider passability at feet & head height
        AABB movedBox = baseBox.move(delta.x, delta.y, delta.z);
        if (level.noCollision(caster, movedBox)) {
            return candidate;
        }
        // Allow gentle 0.6-block step-up onto stairs/slabs/curbs if headroom is clear, NEVER over walls or fences
        AABB stepUpBox = baseBox.move(delta.x, delta.y + 0.62, delta.z);
        AABB headCheck = baseBox.move(0.0, 0.62, 0.0);
        if (level.noCollision(caster, headCheck) && level.noCollision(caster, stepUpBox)) {
            return new Vec3(candidate.x, candidate.y + 0.62, candidate.z);
        }
        return null;
    }

    private static boolean isDestinationSafe(ServerLevel level, Vec3 pos) {
        BlockPos feet = BlockPos.containing(pos.x, pos.y, pos.z);
        BlockPos head = feet.above();
        if (!level.isLoaded(feet) || feet.getY() <= level.getMinBuildHeight() + 2) {
            return false;
        }
        if (isHazardBlock(level.getBlockState(feet)) || isHazardBlock(level.getBlockState(head))) {
            return false;
        }
        // Verify solid floor or safe water within 3 blocks below so players don't blink straight into fatal void/lava
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos below = feet.below(dy);
            BlockState st = level.getBlockState(below);
            if (isHazardBlock(st)) return false;
            if (!st.getCollisionShape(level, below).isEmpty() || st.getFluidState().is(Fluids.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHazardBlock(BlockState state) {
        return state.getFluidState().is(Fluids.LAVA)
                || state.getFluidState().is(Fluids.FLOWING_LAVA)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE);
    }
}
