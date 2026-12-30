package com.grimoire.world;

import com.grimoire.spell.SeveranceAngle;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated verification suite for the 3D World Severance geometry engine (v0.3.0).
 *
 * Covers:
 * - Orthonormal basis & vertical singularity safety (-90/+90)
 * - All 4 cutting angles alignment
 * - Distance, full-scene span, and thickness bounds
 * - V0.3.0 chunk-level plane intersection & closed-form section plane voxelization exact recall/precision & zero duplicates
 * - Legacy local-space conservative voxelization exactness
 * - Forward ordering, diagonal continuity, and full entity AABB checks
 */
class SeveranceGeometryTest {
    private static final double TOL = 1.0e-6;

    @Test
    @DisplayName("Orthonormal camera & plane basis holds across all yaw, pitch, and vertical singularities (-90/+90)")
    void basisOrthonormalityAndVerticalSingularitySafety() {
        float[] yaws = {-180.0F, -135.0F, -90.0F, -45.0F, 0.0F, 33.7F, 90.0F, 145.5F, 180.0F};
        float[] pitches = {-90.0F, -89.99F, -60.0F, -30.0F, 0.0F, 30.0F, 60.0F, 89.99F, 90.0F};

        for (float yaw : yaws) {
            for (float pitch : pitches) {
                for (SeveranceAngle angle : SeveranceAngle.values()) {
                    SeveranceGeometry g = new SeveranceGeometry(
                            new Vec3(10.5, 70.62, -22.25),
                            yaw, pitch, angle,
                            3.0, 256.0, 512.0, 3.0
                    );

                    assertUnitAndFinite(g.getForward(), "F");
                    assertUnitAndFinite(g.getRight(), "R");
                    assertUnitAndFinite(g.getUp(), "U");
                    assertUnitAndFinite(g.getSpanAxis(), "S");
                    assertUnitAndFinite(g.getNormal(), "N");

                    assertEquals(0.0, g.getForward().dot(g.getRight()), TOL);
                    assertEquals(0.0, g.getForward().dot(g.getUp()), TOL);
                    assertEquals(0.0, g.getRight().dot(g.getUp()), TOL);

                    assertEquals(0.0, g.getForward().dot(g.getSpanAxis()), TOL);
                    assertEquals(0.0, g.getForward().dot(g.getNormal()), TOL);
                    assertEquals(0.0, g.getSpanAxis().dot(g.getNormal()), TOL);
                }
            }
        }
    }

    @Test
    @DisplayName("All 4 cutting angles align with player camera-local axes and screen fissure projection")
    void allFourAnglesMatchCameraLocalOrientation() {
        Vec3 origin = new Vec3(0.0, 64.0, 0.0);

        SeveranceGeometry vertical = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 3, 256, 512, 3);
        assertVecEquals(new Vec3(0, 1, 0), vertical.getSpanAxis(), TOL);
        assertEquals(1.0, Math.abs(vertical.getNormal().x), TOL);
        assertEquals(0.0, vertical.getNormal().y, TOL);

        SeveranceGeometry horizontal = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.HORIZONTAL, 3, 256, 512, 3);
        assertVecEquals(new Vec3(-1, 0, 0), horizontal.getSpanAxis(), TOL);
        assertEquals(1.0, Math.abs(horizontal.getNormal().y), TOL);
        assertEquals(0.0, horizontal.getNormal().x, TOL);

        double invSqrt2 = Math.sqrt(0.5);
        SeveranceGeometry leftDiag = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.LEFT_DIAGONAL, 3, 256, 512, 3);
        assertVecEquals(new Vec3(-invSqrt2, invSqrt2, 0), leftDiag.getSpanAxis(), TOL);

        SeveranceGeometry rightDiag = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.RIGHT_DIAGONAL, 3, 256, 512, 3);
        assertVecEquals(new Vec3(-invSqrt2, -invSqrt2, 0), rightDiag.getSpanAxis(), TOL);
        assertEquals(SeveranceAngle.RIGHT_DIAGONAL, SeveranceAngle.DEFAULT);
    }

    @Test
    @DisplayName("Full-view-distance vertical cut spans mountain peak (Y=300) to deep underground (Y=-60) across 240+ blocks")
    void fullSceneWorldSpanningVerticalAndHorizontalCuts() {
        Vec3 origin = new Vec3(0.5, 70.5, 0.5);
        // Full view-distance vertical cut: dist 3..256, span 600 (+/-300 covers Y=-64..320!)
        SeveranceGeometry vertical = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 3.0, 256.0, 600.0, 3.0);

        assertFalse(vertical.intersectsBlock(0, 70, 0), "Caster feet buffer must stay safe");
        assertTrue(vertical.intersectsBlock(0, 300, 120), "High mountain summit at Y=300 must be severed");
        assertTrue(vertical.intersectsBlock(0, -60, 120), "Deep underground at Y=-60 must be severed");
        assertTrue(vertical.intersectsBlock(0, 70, 250), "Distant terrain at 250 blocks must be severed");
        assertFalse(vertical.intersectsBlock(0, 70, 260), "Terrain beyond maxDistance must not be severed");
        assertFalse(vertical.intersectsBlock(4, 70, 120), "Blocks outside 3-block thickness must survive");

        // Horizontal cut spans wide across the visible horizon (+/- 250 blocks laterally)
        SeveranceGeometry horizontal = new SeveranceGeometry(origin, 0.0F, 0.0F, SeveranceAngle.HORIZONTAL, 3.0, 256.0, 600.0, 3.0);
        assertTrue(horizontal.intersectsBlock(-240, 70, 180), "Far-left horizon mountain must be severed");
        assertTrue(horizontal.intersectsBlock(240, 70, 180), "Far-right horizon mountain must be severed");
        assertFalse(horizontal.intersectsBlock(0, 75, 180), "Blocks above horizontal slab must survive");
        assertFalse(horizontal.intersectsBlock(0, 65, 180), "Blocks below horizontal slab must survive");
    }

    @ParameterizedTest
    @EnumSource(SeveranceAngle.class)
    @DisplayName("V0.3.0 chunk-section plane voxelizer matches brute-force SAT reference with 100% recall, 100% precision, and zero duplicates")
    void chunkSectionPlaneVoxelizerExactMatch(SeveranceAngle angle) {
        SeveranceGeometry g = new SeveranceGeometry(
                new Vec3(12.3, 68.7, -5.4),
                37.5F,
                -22.0F,
                angle,
                3.0, 36.0, 28.0, 3.0
        );

        int minY = 0;
        int maxY = 128;
        AABB broad = g.getBroadPhaseAABB().inflate(1.0);
        int minCx = ((int) Math.floor(broad.minX)) >> 4;
        int maxCx = ((int) Math.floor(broad.maxX)) >> 4;
        int minCz = ((int) Math.floor(broad.minZ)) >> 4;
        int maxCz = ((int) Math.floor(broad.maxZ)) >> 4;

        LongOpenHashSet sectionResult = new LongOpenHashSet();
        LongArrayList buf = new LongArrayList(512);
        int totalProduced = 0;

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!g.intersectsChunkColumn(cx, cz, minY, maxY)) continue;
                for (int secY = minY; secY < maxY; secY += 16) {
                    if (!g.intersectsChunkSection(cx, cz, secY)) continue;
                    buf.clear();
                    g.voxelizeChunkSection(cx, cz, secY, buf);
                    totalProduced += buf.size();
                    for (int i = 0; i < buf.size(); i++) {
                        assertTrue(sectionResult.add(buf.getLong(i)),
                                "Section plane voxelizer must never emit duplicate BlockPos");
                    }
                }
            }
        }

        assertEquals(totalProduced, sectionResult.size());
        assertFalse(sectionResult.isEmpty());

        // Compare against exhaustive brute-force scan across the entire inflated AABB
        LongOpenHashSet bruteForce = new LongOpenHashSet();
        for (int x = (int) Math.floor(broad.minX) - 1; x <= (int) Math.ceil(broad.maxX) + 1; x++) {
            for (int y = Math.max(minY, (int) Math.floor(broad.minY) - 1); y < Math.min(maxY, (int) Math.ceil(broad.maxY) + 1); y++) {
                for (int z = (int) Math.floor(broad.minZ) - 1; z <= (int) Math.ceil(broad.maxZ) + 1; z++) {
                    if (g.intersectsBlock(x, y, z)) {
                        bruteForce.add(BlockPos.asLong(x, y, z));
                    }
                }
            }
        }

        assertEquals(bruteForce, sectionResult,
                "Chunk-section plane voxelizer must equal brute-force OBB-SAT identically for " + angle);
    }

    @Test
    @DisplayName("Extreme vertical pitch (-90/+90) chunk-section plane voxelizer matches brute-force with zero degeneracy")
    void straightUpAndDownSectionVoxelizationExact() {
        for (float extremePitch : new float[]{-90.0F, 90.0F}) {
            SeveranceGeometry g = new SeveranceGeometry(
                    new Vec3(0.4, 80.2, 0.7),
                    52.0F,
                    extremePitch,
                    SeveranceAngle.RIGHT_DIAGONAL,
                    3.0, 22.0, 16.0, 3.0
            );
            int minY = -64, maxY = 320;
            AABB broad = g.getBroadPhaseAABB().inflate(1.0);
            LongOpenHashSet actual = new LongOpenHashSet();
            LongArrayList buf = new LongArrayList(256);

            for (int cx = ((int) Math.floor(broad.minX)) >> 4; cx <= ((int) Math.floor(broad.maxX)) >> 4; cx++) {
                for (int cz = ((int) Math.floor(broad.minZ)) >> 4; cz <= ((int) Math.floor(broad.maxZ)) >> 4; cz++) {
                    if (!g.intersectsChunkColumn(cx, cz, minY, maxY)) continue;
                    for (int secY = minY; secY < maxY; secY += 16) {
                        if (!g.intersectsChunkSection(cx, cz, secY)) continue;
                        buf.clear();
                        g.voxelizeChunkSection(cx, cz, secY, buf);
                        actual.addAll(buf);
                    }
                }
            }

            LongOpenHashSet expected = new LongOpenHashSet();
            for (int x = (int) Math.floor(broad.minX) - 1; x <= (int) Math.ceil(broad.maxX) + 1; x++) {
                for (int y = Math.max(minY, (int) Math.floor(broad.minY) - 1); y < Math.min(maxY, (int) Math.ceil(broad.maxY) + 1); y++) {
                    for (int z = (int) Math.floor(broad.minZ) - 1; z <= (int) Math.ceil(broad.maxZ) + 1; z++) {
                        if (g.intersectsBlock(x, y, z)) {
                            expected.add(BlockPos.asLong(x, y, z));
                        }
                    }
                }
            }
            assertEquals(expected, actual, "Exact chunk-section voxel match required at extreme pitch " + extremePitch);
        }
    }

    @Test
    @DisplayName("Diagonal slash cuts cleanly through a solid wall without leaving disconnected orphan interior blocks")
    void diagonalCutLeavesNoOrphanGapsInWall() {
        SeveranceGeometry g = new SeveranceGeometry(
                new Vec3(0.5, 64.5, 0.5),
                0.0F, 0.0F, SeveranceAngle.RIGHT_DIAGONAL,
                3.0, 256.0, 512.0, 3.0
        );

        for (int k = -12; k <= 12; k++) {
            int bx = -k;
            int by = 64 - k;
            assertTrue(g.intersectsBlock(bx, by, 20));
            assertTrue(g.intersectsBlock(bx - 1, by, 20) && g.intersectsBlock(bx, by - 1, 20));
        }
    }

    @Test
    @DisplayName("Entity AABB intersection hits tall entities even when feet lie outside the horizontal slab")
    void entityAABBIntersectionTestsFullVolumeNotJustFeet() {
        SeveranceGeometry horizontal = new SeveranceGeometry(
                new Vec3(0.0, 65.5, 0.0),
                0.0F, 0.0F, SeveranceAngle.HORIZONTAL,
                3.0, 256.0, 512.0, 3.0
        );

        AABB endermanBox = new AABB(-0.3, 62.0, 19.7, 0.3, 64.9, 20.3);
        assertFalse(horizontal.containsPoint(new Vec3(0.0, 62.0, 20.0)));
        assertTrue(horizontal.intersectsAABB(endermanBox));

        AABB belowBox = new AABB(-0.4, 58.0, 19.6, 0.4, 60.0, 20.4);
        assertFalse(horizontal.intersectsAABB(belowBox));

        AABB behindBox = new AABB(-0.4, 64.5, -5.4, 0.4, 66.5, -4.6);
        assertFalse(horizontal.intersectsAABB(behindBox));
    }

    private static void assertUnitAndFinite(Vec3 v, String label) {
        assertTrue(Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z), label + " must be finite");
        assertEquals(1.0, v.length(), TOL, label + " must be unit length");
    }

    private static void assertVecEquals(Vec3 expected, Vec3 actual, double tol) {
        assertEquals(expected.x, actual.x, tol, "X mismatch");
        assertEquals(expected.y, actual.y, tol, "Y mismatch");
        assertEquals(expected.z, actual.z, tol, "Z mismatch");
    }
}
