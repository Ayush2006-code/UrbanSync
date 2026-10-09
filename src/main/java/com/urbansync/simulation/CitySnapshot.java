package com.urbansync.simulation;

import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.Severity;
import com.urbansync.model.TrafficLevel;
import com.urbansync.model.ZoneType;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * An immutable, point-in-time copy of the operational city state that simulations read.
 *
 * <p>All element types are records and all collections are unmodifiable, so one snapshot
 * can be shared safely by many simulation threads at once, and no simulation can change
 * operational data — simulations work on their own local {@link TrafficModel} copies.</p>
 */
public final class CitySnapshot {

    /** Immutable zone state. Centre coordinates refer to the illustrative schematic. */
    public record ZoneState(long id, String code, String name, ZoneType type, int population, double areaSqKm,
                            int criticalFacilities, int drainageIndex, int powerBackupIndex, double waterStorageMl,
                            double waterDemandMld, double centerX, double centerY) {

        public double distanceTo(ZoneState other) {
            return Math.hypot(centerX - other.centerX, centerY - other.centerY);
        }
    }

    /** Immutable road state. */
    public record RoadState(long id, String code, String name, RoadEnums.Type type, long fromZoneId, long toZoneId,
                            int lanes, int capacityVph, int volumeVph, RoadEnums.Status status) {

        public boolean isOpen() {
            return status != RoadEnums.Status.CLOSED;
        }

        public boolean touches(long zoneId) {
            return fromZoneId == zoneId || toZoneId == zoneId;
        }

        public double effectiveCapacity() {
            return TrafficLevel.effectiveCapacity(capacityVph, status);
        }

        public double ratio() {
            return TrafficLevel.ratio(volumeVph, capacityVph, status);
        }

        public TrafficLevel level() {
            return TrafficLevel.classify(volumeVph, capacityVph, status);
        }
    }

    /** Immutable view of an active incident. */
    public record IncidentState(long id, String referenceCode, Severity severity, IncidentCategory category,
                                IncidentStatus status, long zoneId, Long roadId) {
    }

    /** Immutable view of a resource; {@code zoneId} is its current location (incident zone when assigned). */
    public record ResourceState(long id, String code, ResourceType type, ResourceStatus status, long zoneId) {

        public boolean isAvailable() {
            return status == ResourceStatus.AVAILABLE;
        }
    }

    private final List<ZoneState> zones;
    private final List<RoadState> roads;
    private final List<IncidentState> activeIncidents;
    private final List<ResourceState> resources;
    private final long openComplaints;
    private final int baseResponseMinutes;
    private final Instant takenAt;
    private final Map<Long, ZoneState> zonesById;
    private final Map<Long, RoadState> roadsById;

    public CitySnapshot(List<ZoneState> zones, List<RoadState> roads, List<IncidentState> activeIncidents,
                        List<ResourceState> resources, long openComplaints, int baseResponseMinutes, Instant takenAt) {
        this.zones = List.copyOf(zones);
        this.roads = List.copyOf(roads);
        this.activeIncidents = List.copyOf(activeIncidents);
        this.resources = List.copyOf(resources);
        this.openComplaints = openComplaints;
        this.baseResponseMinutes = baseResponseMinutes;
        this.takenAt = takenAt;
        this.zonesById = index(this.zones, ZoneState::id);
        this.roadsById = index(this.roads, RoadState::id);
    }

    private static <T> Map<Long, T> index(List<T> items, Function<T, Long> key) {
        return Collections.unmodifiableMap(items.stream()
                .collect(Collectors.toMap(key, Function.identity(), (a, b) -> a, LinkedHashMap::new)));
    }

    public List<ZoneState> zones() {
        return zones;
    }

    public List<RoadState> roads() {
        return roads;
    }

    public List<IncidentState> activeIncidents() {
        return activeIncidents;
    }

    public List<ResourceState> resources() {
        return resources;
    }

    public long openComplaints() {
        return openComplaints;
    }

    public int baseResponseMinutes() {
        return baseResponseMinutes;
    }

    public Instant takenAt() {
        return takenAt;
    }

    public Optional<ZoneState> zone(long id) {
        return Optional.ofNullable(zonesById.get(id));
    }

    public Optional<RoadState> road(long id) {
        return Optional.ofNullable(roadsById.get(id));
    }

    public List<RoadState> roadsTouching(long zoneId) {
        return roads.stream().filter(r -> r.touches(zoneId)).toList();
    }

    public List<ResourceState> available(ResourceType type) {
        return resources.stream().filter(r -> r.type() == type && r.isAvailable()).toList();
    }

    public long countIncidentsInZone(long zoneId) {
        return activeIncidents.stream().filter(i -> i.zoneId() == zoneId).count();
    }

    public long totalPopulation() {
        return zones.stream().mapToLong(ZoneState::population).sum();
    }
}
