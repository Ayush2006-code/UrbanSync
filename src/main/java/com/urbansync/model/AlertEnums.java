package com.urbansync.model;

/** Enums for alerts. */
public final class AlertEnums {

    private AlertEnums() {
    }

    public enum Severity {
        INFO, WARNING, CRITICAL
    }

    /** PUBLIC alerts are visible to residents; STAFF alerts only to ADMIN and PLANNER. */
    public enum Audience {
        PUBLIC, STAFF
    }

    public enum Source {
        INCIDENT, TRAFFIC, RESOURCE, SYSTEM, MANUAL
    }
}
