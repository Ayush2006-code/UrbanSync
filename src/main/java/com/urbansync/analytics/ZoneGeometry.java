package com.urbansync.analytics;

import com.urbansync.model.Zone;

/**
 * Distances on the illustrative zone schematic. One "unit" is one grid unit of the
 * schematic canvas; neighbouring zones are about 33 units apart. These are relative
 * distances used for ranking and estimates only — not geographic distances.
 */
public final class ZoneGeometry {

    /** Assumed travel time per schematic unit for an emergency vehicle in free-flowing traffic. */
    public static final double MINUTES_PER_UNIT = 0.25;

    private ZoneGeometry() {
    }

    public static double centerX(Zone z) {
        return z.getGridX() + z.getGridW() / 2.0;
    }

    public static double centerY(Zone z) {
        return z.getGridY() + z.getGridH() / 2.0;
    }

    public static double distance(Zone a, Zone b) {
        return distance(centerX(a), centerY(a), centerX(b), centerY(b));
    }

    public static double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x1 - x2, y1 - y2);
    }

    /** Estimated travel minutes between zones, before traffic adjustments. */
    public static double travelMinutes(double distanceUnits, int baseResponseMinutes) {
        return baseResponseMinutes * 0.5 + distanceUnits * MINUTES_PER_UNIT;
    }
}
