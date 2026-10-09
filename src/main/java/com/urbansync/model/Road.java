package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** A road or route segment between two zones (or inside one zone when both are equal). */
public class Road extends BaseEntity {

    private String code;
    private String name;
    private RoadEnums.Type roadType;
    private long fromZoneId;
    private long toZoneId;
    private String fromZoneName;
    private String toZoneName;
    private int lanes;
    private int capacityVph;
    private int currentVolumeVph;
    private double avgSpeedKmph;
    private int speedLimitKmph;
    private RoadEnums.Status status = RoadEnums.Status.OPEN;
    private String statusReason;
    private Instant updatedAt;

    /** Volume divided by effective capacity (0 when closed). */
    public double congestionRatio() {
        return TrafficLevel.ratio(currentVolumeVph, capacityVph, status);
    }

    public TrafficLevel trafficLevel() {
        return TrafficLevel.classify(currentVolumeVph, capacityVph, status);
    }

    public boolean touchesZone(long zoneId) {
        return fromZoneId == zoneId || toZoneId == zoneId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public RoadEnums.Type getRoadType() {
        return roadType;
    }

    public void setRoadType(RoadEnums.Type roadType) {
        this.roadType = roadType;
    }

    public long getFromZoneId() {
        return fromZoneId;
    }

    public void setFromZoneId(long fromZoneId) {
        this.fromZoneId = fromZoneId;
    }

    public long getToZoneId() {
        return toZoneId;
    }

    public void setToZoneId(long toZoneId) {
        this.toZoneId = toZoneId;
    }

    public String getFromZoneName() {
        return fromZoneName;
    }

    public void setFromZoneName(String fromZoneName) {
        this.fromZoneName = fromZoneName;
    }

    public String getToZoneName() {
        return toZoneName;
    }

    public void setToZoneName(String toZoneName) {
        this.toZoneName = toZoneName;
    }

    public int getLanes() {
        return lanes;
    }

    public void setLanes(int lanes) {
        this.lanes = lanes;
    }

    public int getCapacityVph() {
        return capacityVph;
    }

    public void setCapacityVph(int capacityVph) {
        this.capacityVph = capacityVph;
    }

    public int getCurrentVolumeVph() {
        return currentVolumeVph;
    }

    public void setCurrentVolumeVph(int currentVolumeVph) {
        this.currentVolumeVph = currentVolumeVph;
    }

    public double getAvgSpeedKmph() {
        return avgSpeedKmph;
    }

    public void setAvgSpeedKmph(double avgSpeedKmph) {
        this.avgSpeedKmph = avgSpeedKmph;
    }

    public int getSpeedLimitKmph() {
        return speedLimitKmph;
    }

    public void setSpeedLimitKmph(int speedLimitKmph) {
        this.speedLimitKmph = speedLimitKmph;
    }

    public RoadEnums.Status getStatus() {
        return status;
    }

    public void setStatus(RoadEnums.Status status) {
        this.status = status;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("code", code);
        json.put("name", name);
        json.put("roadType", roadType);
        json.put("fromZoneId", fromZoneId);
        json.put("toZoneId", toZoneId);
        json.put("fromZoneName", fromZoneName);
        json.put("toZoneName", toZoneName);
        json.put("lanes", lanes);
        json.put("capacityVph", capacityVph);
        json.put("currentVolumeVph", currentVolumeVph);
        json.put("avgSpeedKmph", avgSpeedKmph);
        json.put("speedLimitKmph", speedLimitKmph);
        json.put("status", status);
        json.put("statusReason", statusReason);
        json.put("congestionRatio", Math.round(congestionRatio() * 1000) / 1000.0);
        json.put("trafficLevel", trafficLevel());
        json.put("updatedAt", updatedAt);
        return json;
    }
}
