package com.grimoire.world;

import com.grimoire.spell.SeveranceAngle;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure 3D spatial cutting plane & oriented bounding box (OBB) geometry engine for World Severance (v0.3.0).
 *
 * Shared single source of truth across:
 *   1. Chunk-level & section-level plane voxelization (terrain destruction)
 *   2. Entity full-AABB spatial execution detection
 *   3. 3D world-space slash wavefront & veil rendering
 *   4. Screen-space GLSL fissure projection (theta matches S = cos(theta)*R + sin(theta)*U)
 *
 * Singularity-free orthonormal camera basis from (yaw, pitch):
 *   F = (-sin(yaw)*cos(pitch), -sin(pitch), cos(yaw)*cos(pitch))  [Forward gaze]
 *   R = (-cos(yaw),            0,          -sin(yaw))             [Camera Right; pitch-independent, zero gimbal lock]
 *   U = (-sin(yaw)*sin(pitch), cos(pitch),  cos(yaw)*sin(pitch))  [Camera Up = R x F]
 *
 * Cutting plane axes:
 *   S = cos(theta) * R + sin(theta) * U
 *   N = normalize(F x S)
 */
public final class SeveranceGeometry {
    private static final double EPSILON = 1.0e-9;

    // Legacy local-space sampling constants (retained for direct bounded tests & helpers)
    private static final double VOXEL_SAMPLE_STEP = 0.5;
    private static final double VOXEL_HALF_DIAGONAL_PAD = 0.90;

    private final Vec3 origin;
    private final Vec3 forward;
    private final Vec3 right;
    private final Vec3 up;
    private final Vec3 spanAxis;
    private final Vec3 normal;

    private final float yawDegrees;
    private final float pitchDegrees;
    private final SeveranceAngle angle;

    private final double startDistance;
    private final double maxDistance;
    private final double halfSpan;
    private final double halfThickness;

    // Precomputed OBB center, half-extents, dominant normal axis, and broad-phase AABB
    private final Vec3 obbCenter;
    private final double halfLength;
    private final AABB broadPhaseAABB;
    private final int dominantNormalAxis; // 0 = X, 1 = Y, 2 = Z
    private final double normalUnitCubeHalfProj;

    public SeveranceGeometry(
            Vec3 origin,
            float yawDegrees,
            float pitchDegrees,
            SeveranceAngle angle,
            double startDistance,
            double maxDistance,
            double totalSpan,
            double thickness
    ) {
        if (origin == null) throw new IllegalArgumentException("origin cannot be null");
        if (!Double.isFinite(origin.x) || !Double.isFinite(origin.y) || !Double.isFinite(origin.z)) {
            throw new IllegalArgumentException("origin must be finite");
        }
        if (!Float.isFinite(yawDegrees) || !Float.isFinite(pitchDegrees)) {
            throw new IllegalArgumentException("yaw and pitch must be finite");
        }

        this.origin = origin;
        this.yawDegrees = yawDegrees;
        this.pitchDegrees = Math.max(-90.0F, Math.min(90.0F, pitchDegrees));
        this.angle = angle != null ? angle : SeveranceAngle.DEFAULT;

        this.startDistance = Math.max(0.0, startDistance);
        this.maxDistance = Math.max(this.startDistance + 0.5, maxDistance);
        this.halfSpan = Math.max(0.25, totalSpan * 0.5);
        this.halfThickness = Math.max(0.25, thickness * 0.5);

        double yawRad = Math.toRadians(this.yawDegrees);
        double pitchRad = Math.toRadians(this.pitchDegrees);

        double sinYaw = Math.sin(yawRad);
        double cosYaw = Math.cos(yawRad);
        double sinPitch = Math.sin(pitchRad);
        double cosPitch = Math.cos(pitchRad);

        // Singularity-free orthonormal camera basis {R, U, F}
        this.forward = new Vec3(-sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch).normalize();
        this.right = new Vec3(-cosYaw, 0.0, -sinYaw).normalize();
        this.up = new Vec3(-sinYaw * sinPitch, cosPitch, cosYaw * sinPitch).normalize();

        double theta = this.angle.getRadians();
        double cosTheta = Math.cos(theta);
        double sinTheta = Math.sin(theta);

        this.spanAxis = new Vec3(
                cosTheta * right.x + sinTheta * up.x,
                cosTheta * right.y + sinTheta * up.y,
                cosTheta * right.z + sinTheta * up.z
        ).normalize();

        this.normal = this.forward.cross(this.spanAxis).normalize();

        double anx = Math.abs(normal.x);
        double any = Math.abs(normal.y);
        double anz = Math.abs(normal.z);
        if (anx >= any && anx >= anz) {
            this.dominantNormalAxis = 0;
        } else if (any >= anx && any >= anz) {
            this.dominantNormalAxis = 1;
        } else {
            this.dominantNormalAxis = 2;
        }
        this.normalUnitCubeHalfProj = 0.5 * (anx + any + anz);

        this.halfLength = (this.maxDistance - this.startDistance) * 0.5;
        double centerForward = (this.startDistance + this.maxDistance) * 0.5;
        this.obbCenter = new Vec3(
                origin.x + forward.x * centerForward,
                origin.y + forward.y * centerForward,
                origin.z + forward.z * centerForward
        );

        // Exact tight world-space bounding box of the OBB for entity broad-phase query
        double ex = Math.abs(forward.x) * halfLength + Math.abs(spanAxis.x) * halfSpan + anx * halfThickness;
        double ey = Math.abs(forward.y) * halfLength + Math.abs(spanAxis.y) * halfSpan + any * halfThickness;
        double ez = Math.abs(forward.z) * halfLength + Math.abs(spanAxis.z) * halfSpan + anz * halfThickness;
        this.broadPhaseAABB = new AABB(
                obbCenter.x - ex, obbCenter.y - ey, obbCenter.z - ez,
                obbCenter.x + ex, obbCenter.y + ey, obbCenter.z + ez
        );
    }

    public Vec3 getOrigin() { return origin; }
    public Vec3 getForward() { return forward; }
    public Vec3 getRight() { return right; }
    public Vec3 getUp() { return up; }
    public Vec3 getSpanAxis() { return spanAxis; }
    public Vec3 getNormal() { return normal; }
    public float getYawDegrees() { return yawDegrees; }
    public float getPitchDegrees() { return pitchDegrees; }
    public SeveranceAngle getAngle() { return angle; }
    public double getStartDistance() { return startDistance; }
    public double getMaxDistance() { return maxDistance; }
    public double getHalfSpan() { return halfSpan; }
    public double getTotalSpan() { return halfSpan * 2.0; }
    public double getHalfThickness() { return halfThickness; }
    public double getThickness() { return halfThickness * 2.0; }
    public Vec3 getObbCenter() { return obbCenter; }
    public double getHalfLength() { return halfLength; }
    public AABB getBroadPhaseAABB() { return broadPhaseAABB; }

    /** Projects world point P onto local forward coordinate relative to origin. */
    public double projectForward(double x, double y, double z) {
        return (x - origin.x) * forward.x + (y - origin.y) * forward.y + (z - origin.z) * forward.z;
    }

    /** Projects world point P onto local span coordinate relative to origin. */
    public double projectSpan(double x, double y, double z) {
        return (x - origin.x) * spanAxis.x + (y - origin.y) * spanAxis.y + (z - origin.z) * spanAxis.z;
    }

    /** Projects world point P onto local normal (signed depth) coordinate relative to origin. */
    public double projectDepth(double x, double y, double z) {
        return (x - origin.x) * normal.x + (y - origin.y) * normal.y + (z - origin.z) * normal.z;
    }

    /** Converts local slab coordinates (f, s, n) back to world coordinates. */
    public Vec3 localToWorld(double f, double s, double n) {
        return new Vec3(
                origin.x + forward.x * f + spanAxis.x * s + normal.x * n,
                origin.y + forward.y * f + spanAxis.y * s + normal.y * n,
                origin.z + forward.z * f + spanAxis.z * s + normal.z * n
        );
    }

    /** Point containment check against the oriented slab. */
    public boolean containsPoint(Vec3 p) {
        double f = projectForward(p.x, p.y, p.z);
        if (f < startDistance || f > maxDistance) return false;
        double s = projectSpan(p.x, p.y, p.z);
        if (Math.abs(s) > halfSpan) return false;
        double d = projectDepth(p.x, p.y, p.z);
        return Math.abs(d) <= halfThickness;
    }

    /** Exact SAT intersection between this cutting OBB and a unit block cube [bx..bx+1, by..by+1, bz..bz+1]. */
    public boolean intersectsBlock(int bx, int by, int bz) {
        return intersectsBox(bx + 0.5, by + 0.5, bz + 0.5, 0.5, 0.5, 0.5);
    }

    /** Exact SAT intersection between this cutting OBB and a chunk column [cx*16..+16, minY..maxY, cz*16..+16]. */
    public boolean intersectsChunkColumn(int chunkX, int chunkZ, int minBuildY, int maxBuildY) {
        double cx = (chunkX << 4) + 8.0;
        double cz = (chunkZ << 4) + 8.0;
        double cy = (minBuildY + maxBuildY) * 0.5;
        double hy = (maxBuildY - minBuildY) * 0.5;
        return intersectsBox(cx, cy, cz, 8.0, hy, 8.0);
    }

    /** Exact SAT intersection between this cutting OBB and a 16x16x16 chunk section cube. */
    public boolean intersectsChunkSection(int chunkX, int chunkZ, int sectionMinY) {
        double cx = (chunkX << 4) + 8.0;
        double cy = sectionMinY + 8.0;
        double cz = (chunkZ << 4) + 8.0;
        return intersectsBox(cx, cy, cz, 8.0, 8.0, 8.0);
    }

    /**
     * Computes exact minimum forward projection distance of a 16x16x16 chunk section cube along F.
     * Used to sort loaded intersecting sections cleanly from nearest to farthest.
     */
    public double estimateSectionMinForward(int chunkX, int chunkZ, int sectionMinY) {
        double cx = (chunkX << 4) + 8.0;
        double cy = sectionMinY + 8.0;
        double cz = (chunkZ << 4) + 8.0;
        double centerF = projectForward(cx, cy, cz);
        double halfExtentF = 8.0 * (Math.abs(forward.x) + Math.abs(forward.y) + Math.abs(forward.z));
        return centerF - halfExtentF;
    }

    /**
     * High-speed closed-form plane-guided exact voxelization for a single 16x16x16 chunk section.
     *
     * Solves the plane equation analytically along the dominant normal axis (guaranteed |n_dom| >= 1/sqrt(3)),
     * visiting only the thin slab band inside the section (typically 5-8 blocks thick instead of scanning all 4096 blocks).
     *
     * Guarantees:
     * - 100% mathematical recall (zero missed boundary blocks)
     * - 100% precision (exact 15-axis SAT OBB-vs-AABB validation)
     * - Zero duplicate BlockPos by construction (no HashSet allocation required)
     *
     * @param chunkX      chunk X coordinate
     * @param chunkZ      chunk Z coordinate
     * @param sectionMinY section lower Y bound (multiple of 16)
     * @param out         reusable destination LongArrayList receiving packed BlockPos longs
     */
    public void voxelizeChunkSection(int chunkX, int chunkZ, int sectionMinY, LongArrayList out) {
        int x0 = chunkX << 4;
        int y0 = sectionMinY;
        int z0 = chunkZ << 4;
        int xMax = x0 + 15;
        int yMax = y0 + 15;
        int zMax = z0 + 15;

        double ox = origin.x, oy = origin.y, oz = origin.z;
        double nx = normal.x, ny = normal.y, nz = normal.z;
        double maxNormalDist = halfThickness + normalUnitCubeHalfProj + 0.01;

        if (dominantNormalAxis == 0) {
            // Solve x_plane(y, z) = ox - (ny*(y+0.5-oy) + nz*(z+0.5-oz)) / nx
            double invNx = 1.0 / nx;
            double band = maxNormalDist / Math.abs(nx);
            for (int by = y0; by <= yMax; by++) {
                double dy = (by + 0.5) - oy;
                for (int bz = z0; bz <= zMax; bz++) {
                    double dz = (bz + 0.5) - oz;
                    double xCenter = ox - (ny * dy + nz * dz) * invNx;
                    int minX = Math.max(x0, (int) Math.floor(xCenter - band - 0.5));
                    int maxX = Math.min(xMax, (int) Math.ceil(xCenter + band - 0.5));
                    for (int bx = minX; bx <= maxX; bx++) {
                        if (intersectsBlock(bx, by, bz)) {
                            out.add(BlockPos.asLong(bx, by, bz));
                        }
                    }
                }
            }
        } else if (dominantNormalAxis == 1) {
            // Solve y_plane(x, z) = oy - (nx*(x+0.5-ox) + nz*(z+0.5-oz)) / ny
            double invNy = 1.0 / ny;
            double band = maxNormalDist / Math.abs(ny);
            for (int bx = x0; bx <= xMax; bx++) {
                double dx = (bx + 0.5) - ox;
                for (int bz = z0; bz <= zMax; bz++) {
                    double dz = (bz + 0.5) - oz;
                    double yCenter = oy - (nx * dx + nz * dz) * invNy;
                    int minY = Math.max(y0, (int) Math.floor(yCenter - band - 0.5));
                    int maxY = Math.min(yMax, (int) Math.ceil(yCenter + band - 0.5));
                    for (int by = minY; by <= maxY; by++) {
                        if (intersectsBlock(bx, by, bz)) {
                            out.add(BlockPos.asLong(bx, by, bz));
                        }
                    }
                }
            }
        } else {
            // Solve z_plane(x, y) = oz - (nx*(x+0.5-ox) + ny*(y+0.5-oy)) / nz
            double invNz = 1.0 / nz;
            double band = maxNormalDist / Math.abs(nz);
            for (int bx = x0; bx <= xMax; bx++) {
                double dx = (bx + 0.5) - ox;
                for (int by = y0; by <= yMax; by++) {
                    double dy = (by + 0.5) - oy;
                    double zCenter = oz - (nx * dx + ny * dy) * invNz;
                    int minZ = Math.max(z0, (int) Math.floor(zCenter - band - 0.5));
                    int maxZ = Math.min(zMax, (int) Math.ceil(zCenter + band - 0.5));
                    for (int bz = minZ; bz <= maxZ; bz++) {
                        if (intersectsBlock(bx, by, bz)) {
                            out.add(BlockPos.asLong(bx, by, bz));
                        }
                    }
                }
            }
        }
    }

    /** Exact SAT intersection between this cutting OBB and an arbitrary world AABB (e.g., entity bounding box). */
    public boolean intersectsAABB(AABB box) {
        double cx = (box.minX + box.maxX) * 0.5;
        double cy = (box.minY + box.maxY) * 0.5;
        double cz = (box.minZ + box.maxZ) * 0.5;
        double hx = (box.maxX - box.minX) * 0.5;
        double hy = (box.maxY - box.minY) * 0.5;
        double hz = (box.maxZ - box.minZ) * 0.5;
        return intersectsBox(cx, cy, cz, hx, hy, hz);
    }

    /**
     * Exact 15-axis Separating Axis Theorem (SAT) test between this OBB and an AABB defined by center and half-extents.
     */
    public boolean intersectsBox(double acx, double acy, double acz, double ahx, double ahy, double ahz) {
        double tx = acx - obbCenter.x;
        double ty = acy - obbCenter.y;
        double tz = acz - obbCenter.z;

        double a0x = forward.x,  a0y = forward.y,  a0z = forward.z;
        double a1x = spanAxis.x, a1y = spanAxis.y, a1z = spanAxis.z;
        double a2x = normal.x,   a2y = normal.y,   a2z = normal.z;

        // 1. Test 3 world AABB axes: X, Y, Z
        double rObbX = Math.abs(a0x) * halfLength + Math.abs(a1x) * halfSpan + Math.abs(a2x) * halfThickness;
        if (Math.abs(tx) > ahx + rObbX + EPSILON) return false;

        double rObbY = Math.abs(a0y) * halfLength + Math.abs(a1y) * halfSpan + Math.abs(a2y) * halfThickness;
        if (Math.abs(ty) > ahy + rObbY + EPSILON) return false;

        double rObbZ = Math.abs(a0z) * halfLength + Math.abs(a1z) * halfSpan + Math.abs(a2z) * halfThickness;
        if (Math.abs(tz) > ahz + rObbZ + EPSILON) return false;

        // 2. Test 3 OBB local axes: F, S, N
        double projF = tx * a0x + ty * a0y + tz * a0z;
        double rAabbF = ahx * Math.abs(a0x) + ahy * Math.abs(a0y) + ahz * Math.abs(a0z);
        if (Math.abs(projF) > halfLength + rAabbF + EPSILON) return false;

        double projS = tx * a1x + ty * a1y + tz * a1z;
        double rAabbS = ahx * Math.abs(a1x) + ahy * Math.abs(a1y) + ahz * Math.abs(a1z);
        if (Math.abs(projS) > halfSpan + rAabbS + EPSILON) return false;

        double projN = tx * a2x + ty * a2y + tz * a2z;
        double rAabbN = ahx * Math.abs(a2x) + ahy * Math.abs(a2y) + ahz * Math.abs(a2z);
        if (Math.abs(projN) > halfThickness + rAabbN + EPSILON) return false;

        // 3. Test 9 edge cross-product axes: {eX, eY, eZ} x {A0, A1, A2}
        if (separatedOnCrossAxis(0.0, -a0z, a0y, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(0.0, -a1z, a1y, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(0.0, -a2z, a2y, tx, ty, tz, ahx, ahy, ahz)) return false;

        if (separatedOnCrossAxis(a0z, 0.0, -a0x, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(a1z, 0.0, -a1x, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(a2z, 0.0, -a2x, tx, ty, tz, ahx, ahy, ahz)) return false;

        if (separatedOnCrossAxis(-a0y, a0x, 0.0, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(-a1y, a1x, 0.0, tx, ty, tz, ahx, ahy, ahz)) return false;
        if (separatedOnCrossAxis(-a2y, a2x, 0.0, tx, ty, tz, ahx, ahy, ahz)) return false;

        return true;
    }

    private boolean separatedOnCrossAxis(
            double lx, double ly, double lz,
            double tx, double ty, double tz,
            double ahx, double ahy, double ahz
    ) {
        double lenSq = lx * lx + ly * ly + lz * lz;
        if (lenSq < 1.0e-12) {
            return false;
        }
        double dist = Math.abs(tx * lx + ty * ly + tz * lz);
        double rAabb = ahx * Math.abs(lx) + ahy * Math.abs(ly) + ahz * Math.abs(lz);
        double rObb = halfLength * Math.abs(forward.x * lx + forward.y * ly + forward.z * lz)
                + halfSpan * Math.abs(spanAxis.x * lx + spanAxis.y * ly + spanAxis.z * lz)
                + halfThickness * Math.abs(normal.x * lx + normal.y * ly + normal.z * lz);
        return dist > rAabb + rObb + EPSILON;
    }

    /**
     * Generates all unique candidate block positions intersecting the 3D cutting slab,
     * partitioned into forward-distance buckets (1 block per bucket from startDistance to maxDistance).
     * Retained for small bounded slabs & unit test comparisons.
     */
    public List<LongArrayList> generateForwardBuckets(int minBuildY, int maxBuildY) {
        double forwardSpan = maxDistance - startDistance;
        int bucketCount = Math.max(1, (int) Math.ceil(forwardSpan));
        List<LongArrayList> buckets = new ArrayList<>(bucketCount);
        for (int i = 0; i < bucketCount; i++) {
            buckets.add(new LongArrayList(256));
        }

        int estimatedBlocks = (int) Math.min(120_000, Math.ceil((forwardSpan + 2) * (halfSpan * 2 + 2) * (halfThickness * 2 + 2) * 1.15));
        LongOpenHashSet visited = new LongOpenHashSet(Math.max(1024, estimatedBlocks));

        double fStart = startDistance - VOXEL_HALF_DIAGONAL_PAD;
        double fEnd = maxDistance + VOXEL_HALF_DIAGONAL_PAD;
        double sStart = -halfSpan - VOXEL_HALF_DIAGONAL_PAD;
        double sEnd = halfSpan + VOXEL_HALF_DIAGONAL_PAD;
        double nStart = -halfThickness - VOXEL_HALF_DIAGONAL_PAD;
        double nEnd = halfThickness + VOXEL_HALF_DIAGONAL_PAD;

        int fSteps = (int) Math.ceil((fEnd - fStart) / VOXEL_SAMPLE_STEP);
        int sSteps = (int) Math.ceil((sEnd - sStart) / VOXEL_SAMPLE_STEP);
        int nSteps = (int) Math.ceil((nEnd - nStart) / VOXEL_SAMPLE_STEP);

        double ox = origin.x, oy = origin.y, oz = origin.z;
        double fx = forward.x, fy = forward.y, fz = forward.z;
        double sx = spanAxis.x, sy = spanAxis.y, sz = spanAxis.z;
        double nx = normal.x, ny = normal.y, nz = normal.z;

        for (int fi = 0; fi <= fSteps; fi++) {
            double f = fStart + fi * VOXEL_SAMPLE_STEP;
            double bfx = ox + fx * f;
            double bfy = oy + fy * f;
            double bfz = oz + fz * f;

            for (int si = 0; si <= sSteps; si++) {
                double s = sStart + si * VOXEL_SAMPLE_STEP;
                double bsx = bfx + sx * s;
                double bsy = bfy + sy * s;
                double bsz = bfz + sz * s;

                for (int ni = 0; ni <= nSteps; ni++) {
                    double n = nStart + ni * VOXEL_SAMPLE_STEP;
                    double wx = bsx + nx * n;
                    double wy = bsy + ny * n;
                    double wz = bsz + nz * n;

                    int by = (int) Math.floor(wy);
                    if (by < minBuildY || by >= maxBuildY) {
                        continue;
                    }
                    int bx = (int) Math.floor(wx);
                    int bz = (int) Math.floor(wz);

                    long packed = BlockPos.asLong(bx, by, bz);
                    if (!visited.add(packed)) {
                        continue;
                    }

                    if (intersectsBlock(bx, by, bz)) {
                        double centerF = projectForward(bx + 0.5, by + 0.5, bz + 0.5);
                        int bucketIdx = (int) Math.floor(centerF - startDistance);
                        if (bucketIdx < 0) bucketIdx = 0;
                        else if (bucketIdx >= bucketCount) bucketIdx = bucketCount - 1;
                        buckets.get(bucketIdx).add(packed);
                    }
                }
            }
        }

        return buckets;
    }

    /** Convenience helper returning all unique intersecting block positions as packed longs. */
    public LongOpenHashSet generateCandidateBlockSet(int minBuildY, int maxBuildY) {
        List<LongArrayList> buckets = generateForwardBuckets(minBuildY, maxBuildY);
        int total = 0;
        for (LongArrayList b : buckets) total += b.size();
        LongOpenHashSet result = new LongOpenHashSet(Math.max(16, total));
        for (LongArrayList b : buckets) {
            result.addAll(b);
        }
        return result;
    }
}
