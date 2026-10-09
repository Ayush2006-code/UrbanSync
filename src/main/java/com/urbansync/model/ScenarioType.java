package com.urbansync.model;

/** The six supported what-if scenarios and the kind of target each one acts on. */
public enum ScenarioType {
    ROAD_CLOSURE(TargetKind.ROAD),
    HEAVY_RAIN(TargetKind.ZONE),
    MAJOR_FIRE(TargetKind.ZONE),
    POWER_FAILURE(TargetKind.ZONE),
    WATER_SHORTAGE(TargetKind.ZONE),
    MAJOR_ACCIDENT(TargetKind.ROAD);

    public enum TargetKind { ZONE, ROAD }

    private final TargetKind targetKind;

    ScenarioType(TargetKind targetKind) {
        this.targetKind = targetKind;
    }

    public TargetKind targetKind() {
        return targetKind;
    }

    /** Name of the parameter that holds the target id ("zoneId" or "roadId"). */
    public String targetParameter() {
        return targetKind == TargetKind.ZONE ? "zoneId" : "roadId";
    }
}
