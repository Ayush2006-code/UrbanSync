package com.urbansync.model;

/** Enums describing roads. */
public final class RoadEnums {

    private RoadEnums() {
    }

    public enum Type {
        HIGHWAY, ARTERIAL, COLLECTOR, LOCAL;

        /** Major roads carry through-traffic and matter more in simulations. */
        public boolean isMajor() {
            return this == HIGHWAY || this == ARTERIAL;
        }
    }

    /** Operational status; RESTRICTED roads run at 60% of design capacity. */
    public enum Status {
        OPEN(1.0), RESTRICTED(0.6), CLOSED(0.0);

        private final double capacityFactor;

        Status(double capacityFactor) {
            this.capacityFactor = capacityFactor;
        }

        public double capacityFactor() {
            return capacityFactor;
        }
    }
}
