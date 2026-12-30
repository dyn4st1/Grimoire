package com.grimoire.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shared wall-occlusion and solid-surface raycast utilities for combat spells (v0.4.1).
 * Prevents Wind Gust, Rift Slash, Frost Ring, and Thunder Lance from damaging targets behind solid walls.
 */
public final class SpellOcclusionHelper {
    private SpellOcclusionHelper() {}

    public static Vec3 lookVector(float yawDeg, float pitchDeg) {
        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch
        ).normalize();
    }

    /**
     * Checks unobstructed collider line-of-sight from origin to target point (blocks solid walls & gates).
     */
    public static boolean hasSolidLineOfSight(Level level, Vec3 from, Vec3 to, Entity viewer) {
        if (from.distanceToSqr(to) < 0.04) return true;
        ClipContext ctx = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer);
        BlockHitResult hit = level.clip(ctx);
        return hit.getType() == HitResult.Type.MISS;
    }

    /**
     * Checks line-of-sight for Rift Slash: passes cleanly through fragile foliage/cobwebs
     * (which Rift Slash slices), but strictly stops at any solid structural wall block!
     */
    public static boolean hasRiftLineOfSight(Level level, Vec3 from, Vec3 to, Entity viewer) {
        Vec3 delta = to.subtract(from);
        double dist = delta.length();
        if (dist < 0.25) return true;
        Vec3 dir = delta.scale(1.0 / dist);
        double step = 0.28;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (double d = 0.35; d < dist - 0.18; d += step) {
            double px = from.x + dir.x * d;
            double py = from.y + dir.y * d;
            double pz = from.z + dir.z * d;
            cursor.set(Math.floor(px), Math.floor(py), Math.floor(pz));
            if (!level.isLoaded(cursor)) return false;
            BlockState state = level.getBlockState(cursor);
            if (state.isAir() || RiftSlashSpell.isFragileSeverable(state)) {
                continue;
            }
            // Any non-fragile block with a solid collision shape blocks Rift Slash
            if (!state.getCollisionShape(level, cursor).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the exact distance along a ray until the first solid collider wall (capped at maxRange).
     */
    public static double computeSolidStopDistance(Level level, Vec3 origin, Vec3 dir, double maxRange, Entity viewer) {
        Vec3 end = origin.add(dir.scale(maxRange));
        ClipContext ctx = new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer);
        BlockHitResult hit = level.clip(ctx);
        if (hit.getType() == HitResult.Type.BLOCK) {
            return origin.distanceTo(hit.getLocation());
        }
        return maxRange;
    }
}
