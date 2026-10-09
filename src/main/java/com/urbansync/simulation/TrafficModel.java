package com.urbansync.simulation;

import com.urbansync.model.TrafficLevel;
import com.urbansync.simulation.CitySnapshot.RoadState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A private, mutable "what-if" copy of road volumes and capacities.
 *
 * <p>Each simulation run creates its own model from the immutable snapshot, so the model
 * is confined to one thread and never shared. Changing it never changes the snapshot or
 * the database.</p>
 */
public final class TrafficModel {

    private final CitySnapshot snapshot;
    private final Map<Long, Double> volume = new HashMap<>();
    private final Map<Long, Double> capacity = new HashMap<>();

    public TrafficModel(CitySnapshot snapshot) {
        this.snapshot = snapshot;
        for (RoadState r : snapshot.roads()) {
            volume.put(r.id(), (double) r.volumeVph());
            capacity.put(r.id(), r.effectiveCapacity());
        }
    }

    public double volume(long roadId) {
        return volume.getOrDefault(roadId, 0.0);
    }

    public double capacity(long roadId) {
        return capacity.getOrDefault(roadId, 0.0);
    }

    public boolean isOpen(long roadId) {
        return capacity(roadId) > 0;
    }

    /** Volume / effective capacity; 0 for a closed road. */
    public double ratio(long roadId) {
        double cap = capacity(roadId);
        return cap <= 0 ? 0 : volume(roadId) / cap;
    }

    public TrafficLevel level(long roadId) {
        return isOpen(roadId) ? TrafficLevel.ofRatio(ratio(roadId)) : TrafficLevel.CLOSED;
    }

    /** Closes a road and returns the traffic volume that must go elsewhere. */
    public double close(long roadId) {
        double displaced = volume(roadId);
        volume.put(roadId, 0.0);
        capacity.put(roadId, 0.0);
        return displaced;
    }

    /** Multiplies a road's effective capacity (e.g. 0.75 when traffic signals fail). */
    public void scaleCapacity(long roadId, double factor) {
        capacity.put(roadId, capacity(roadId) * factor);
    }

    public void setVolume(long roadId, double vph) {
        volume.put(roadId, Math.max(0, vph));
    }

    /**
     * Spreads {@code displaced} vehicles/hour over the open alternative roads: first in
     * proportion to spare capacity; any overflow beyond total spare capacity in proportion
     * to capacity. Alternatives are processed in id order so results are deterministic.
     */
    public void redistribute(double displaced, Collection<RoadState> alternatives) {
        List<RoadState> open = new ArrayList<>(alternatives.stream().filter(r -> isOpen(r.id())).toList());
        open.sort(Comparator.comparingLong(RoadState::id));
        if (open.isEmpty() || displaced <= 0) {
            return;
        }
        double totalSpare = open.stream().mapToDouble(r -> spare(r.id())).sum();
        double totalCapacity = open.stream().mapToDouble(r -> capacity(r.id())).sum();
        Map<Long, Double> additions = new LinkedHashMap<>();
        if (totalSpare >= displaced) {
            for (RoadState r : open) {
                additions.put(r.id(), displaced * spare(r.id()) / totalSpare);
            }
        } else {
            double overflow = displaced - totalSpare;
            for (RoadState r : open) {
                additions.put(r.id(), spare(r.id()) + overflow * capacity(r.id()) / totalCapacity);
            }
        }
        additions.forEach((id, add) -> volume.put(id, volume(id) + add));
    }

    private double spare(long roadId) {
        return Math.max(0, capacity(roadId) - volume(roadId));
    }

    /** Average ratio of the open roads touching a zone, or 0 when it has none. */
    public double averageRatioAround(long zoneId) {
        return snapshot.roadsTouching(zoneId).stream()
                .filter(r -> isOpen(r.id()))
                .mapToDouble(r -> ratio(r.id()))
                .average().orElse(0);
    }

    /** Average ratio of the given roads that are open in this model. */
    public double averageRatio(Collection<RoadState> roads) {
        return roads.stream().filter(r -> isOpen(r.id())).mapToDouble(r -> ratio(r.id())).average().orElse(0);
    }

    /** Number of roads in the collection at HEAVY or SEVERE level. */
    public long congestedCount(Collection<RoadState> roads) {
        return roads.stream().filter(r -> level(r.id()).isCongested()).count();
    }

    /**
     * Multiplier applied to emergency travel times in a zone:
     * 1 + 1.5 x (average congestion above 0.60).
     */
    public double travelMultiplier(long zoneId) {
        return 1 + Math.max(0, averageRatioAround(zoneId) - 0.60) * 1.5;
    }
}
