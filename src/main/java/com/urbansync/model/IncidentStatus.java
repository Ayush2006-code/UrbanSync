package com.urbansync.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Incident lifecycle with an explicit transition table, so invalid jumps
 * (for example CLOSED back to REPORTED) are rejected by the service layer.
 */
public enum IncidentStatus {
    REPORTED,
    ACKNOWLEDGED,
    DISPATCHED,
    IN_PROGRESS,
    RESOLVED,
    CLOSED,
    CANCELLED;

    /** An active incident still needs attention and may hold resources. */
    public boolean isActive() {
        return this == REPORTED || this == ACKNOWLEDGED || this == DISPATCHED || this == IN_PROGRESS;
    }

    /** Statuses in which the incident is waiting for a resource to be dispatched. */
    public boolean isAwaitingDispatch() {
        return this == REPORTED || this == ACKNOWLEDGED;
    }

    /** Statuses that end the incident's operational life (resources are released). */
    public boolean isTerminalForResources() {
        return this == RESOLVED || this == CLOSED || this == CANCELLED;
    }

    /** The statuses this status may move to. */
    public Set<IncidentStatus> allowedNext() {
        return switch (this) {
            case REPORTED -> EnumSet.of(ACKNOWLEDGED, DISPATCHED, CANCELLED);
            case ACKNOWLEDGED -> EnumSet.of(DISPATCHED, IN_PROGRESS, RESOLVED, CANCELLED);
            case DISPATCHED -> EnumSet.of(IN_PROGRESS, RESOLVED, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(RESOLVED);
            case RESOLVED -> EnumSet.of(CLOSED, IN_PROGRESS);
            case CLOSED, CANCELLED -> EnumSet.noneOf(IncidentStatus.class);
        };
    }

    public boolean canMoveTo(IncidentStatus next) {
        return allowedNext().contains(next);
    }

    public static Set<IncidentStatus> activeStatuses() {
        return EnumSet.of(REPORTED, ACKNOWLEDGED, DISPATCHED, IN_PROGRESS);
    }
}
