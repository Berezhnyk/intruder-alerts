package com.intruderalerts.client;

/**
 * Converts a horizontal offset (target minus observer) into an 8-point compass direction,
 * using Minecraft's axis convention: north is -Z, east is +X.
 */
public final class Compass {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private Compass() {
    }

    public static String cardinal(double dx, double dz) {
        double bearing = Math.toDegrees(Math.atan2(dx, -dz));
        int index = ((int) Math.round(bearing / 45.0) % 8 + 8) % 8;
        return POINTS[index];
    }
}
