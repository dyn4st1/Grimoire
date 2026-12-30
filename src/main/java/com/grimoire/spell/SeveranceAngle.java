package com.grimoire.spell;

import net.minecraft.network.chat.Component;

/**
 * The four supported camera-local cutting plane orientations for World Severance.
 *
 * Angle convention in camera-local basis (R = camera right, U = camera up):
 *   S = cos(theta) * R + sin(theta) * U
 *
 * In OpenGL screen space (+x right, +y up), the projected screen fissure runs
 * along (cos(theta), sin(theta)), guaranteeing 1:1 visual and world-space alignment:
 *   - RIGHT_DIAGONAL (-45 deg, default): top-left to bottom-right (\)
 *   - VERTICAL       (90 deg):           bottom to top (|)
 *   - HORIZONTAL     (0 deg):            left to right (-)
 *   - LEFT_DIAGONAL  (+45 deg):          bottom-left to top-right (/)
 */
public enum SeveranceAngle {
    RIGHT_DIAGONAL(0, -45.0, "grimoire.angle.right_diagonal"),
    VERTICAL(1, 90.0, "grimoire.angle.vertical"),
    HORIZONTAL(2, 0.0, "grimoire.angle.horizontal"),
    LEFT_DIAGONAL(3, 45.0, "grimoire.angle.left_diagonal");

    public static final SeveranceAngle DEFAULT = RIGHT_DIAGONAL;

    private final int id;
    private final double degrees;
    private final double radians;
    private final String translationKey;

    SeveranceAngle(int id, double degrees, String translationKey) {
        this.id = id;
        this.degrees = degrees;
        this.radians = Math.toRadians(degrees);
        this.translationKey = translationKey;
    }

    public int getId() {
        return id;
    }

    public double getDegrees() {
        return degrees;
    }

    public double getRadians() {
        return radians;
    }

    public float getRadiansF() {
        return (float) radians;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public Component getDisplayName() {
        return Component.translatable(translationKey);
    }

    public SeveranceAngle next() {
        SeveranceAngle[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static SeveranceAngle byId(int id) {
        for (SeveranceAngle angle : values()) {
            if (angle.id == id) {
                return angle;
            }
        }
        return DEFAULT;
    }
}
