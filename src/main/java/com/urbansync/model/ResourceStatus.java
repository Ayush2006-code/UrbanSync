package com.urbansync.model;

/**
 * Resource availability. ASSIGNED is set only by the assignment workflow,
 * never directly by a user, so it always agrees with resource_assignments.
 */
public enum ResourceStatus {
    AVAILABLE,
    ASSIGNED,
    MAINTENANCE,
    OFFLINE;

    /** Statuses a user may set manually. */
    public boolean isManuallySettable() {
        return this != ASSIGNED;
    }
}
