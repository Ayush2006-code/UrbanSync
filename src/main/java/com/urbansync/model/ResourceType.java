package com.urbansync.model;

/** Kinds of city response resources. */
public enum ResourceType {
    AMBULANCE("Ambulance"),
    FIRE_ENGINE("Fire engine"),
    POLICE_UNIT("Police unit"),
    UTILITY_TEAM("Utility team"),
    EMERGENCY_SUPPORT("Emergency support unit");

    private final String label;

    ResourceType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
