package com.urbansync.model;

/**
 * The single, shared definition of traffic levels used by the dashboard, the traffic
 * module, the digital twin and the simulations.
 *
 * <pre>
 *   ratio = volume / effective capacity      (effective = design capacity x status factor)
 *   FREE      ratio &lt; 0.50
 *   MODERATE  0.50 &lt;= ratio &lt; 0.70
 *   HEAVY     0.70 &lt;= ratio &lt; 0.85
 *   SEVERE    ratio &gt;= 0.85
 *   CLOSED    road status is CLOSED
 * </pre>
 */
public enum TrafficLevel {
    FREE, MODERATE, HEAVY, SEVERE, CLOSED;

    public static final double MODERATE_FROM = 0.50;
    public static final double HEAVY_FROM = 0.70;
    public static final double SEVERE_FROM = 0.85;

    public static TrafficLevel ofRatio(double ratio) {
        if (ratio >= SEVERE_FROM) {
            return SEVERE;
        }
        if (ratio >= HEAVY_FROM) {
            return HEAVY;
        }
        if (ratio >= MODERATE_FROM) {
            return MODERATE;
        }
        return FREE;
    }

    /** Effective capacity in vehicles per hour after applying the road status. */
    public static double effectiveCapacity(int designCapacityVph, RoadEnums.Status status) {
        return designCapacityVph * status.capacityFactor();
    }

    /** Volume/capacity ratio; 0 for a closed road. */
    public static double ratio(int volumeVph, int designCapacityVph, RoadEnums.Status status) {
        double capacity = effectiveCapacity(designCapacityVph, status);
        return capacity <= 0 ? 0.0 : volumeVph / capacity;
    }

    public static TrafficLevel classify(int volumeVph, int designCapacityVph, RoadEnums.Status status) {
        if (status == RoadEnums.Status.CLOSED) {
            return CLOSED;
        }
        return ofRatio(ratio(volumeVph, designCapacityVph, status));
    }

    /** HEAVY or SEVERE. */
    public boolean isCongested() {
        return this == HEAVY || this == SEVERE;
    }
}
