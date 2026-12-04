package com.urbansync.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Incident categories, each with the resource types that normally respond to it. */
public enum IncidentCategory {
    FIRE(EnumSet.of(ResourceType.FIRE_ENGINE, ResourceType.AMBULANCE, ResourceType.POLICE_UNIT)),
    MEDICAL(EnumSet.of(ResourceType.AMBULANCE)),
    ACCIDENT(EnumSet.of(ResourceType.AMBULANCE, ResourceType.POLICE_UNIT, ResourceType.EMERGENCY_SUPPORT)),
    CRIME(EnumSet.of(ResourceType.POLICE_UNIT)),
    FLOOD(EnumSet.of(ResourceType.UTILITY_TEAM, ResourceType.EMERGENCY_SUPPORT)),
    POWER(EnumSet.of(ResourceType.UTILITY_TEAM)),
    WATER(EnumSet.of(ResourceType.UTILITY_TEAM)),
    INFRASTRUCTURE(EnumSet.of(ResourceType.UTILITY_TEAM, ResourceType.POLICE_UNIT)),
    OTHER(EnumSet.allOf(ResourceType.class));

    private final Set<ResourceType> respondingTypes;

    IncidentCategory(Set<ResourceType> respondingTypes) {
        this.respondingTypes = Collections.unmodifiableSet(respondingTypes);
    }

    public Set<ResourceType> respondingTypes() {
        return respondingTypes;
    }
}
