package com.urbansync.simulation;

import com.urbansync.analytics.ZoneGeometry;
import com.urbansync.model.ResourceType;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.CitySnapshot.ResourceState;
import com.urbansync.simulation.CitySnapshot.RoadState;
import com.urbansync.simulation.CitySnapshot.ZoneState;
import com.urbansync.simulation.SimulationResult.ResourceNeed;
import com.urbansync.simulation.SimulationResult.RoadImpact;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Template for all scenario simulators: {@link #simulate} is final and performs the
 * common checks, while each subclass implements {@link #run} with its own rules
 * (Template Method pattern + polymorphism). Shared helpers cover rounding, response
 * time estimates, resource matching and road impact reporting.
 */
public abstract class AbstractScenarioSimulator implements ScenarioSimulator {

    private final ScenarioType type;
    private final String title;

    protected AbstractScenarioSimulator(ScenarioType type, String title) {
        this.type = type;
        this.title = title;
    }

    @Override
    public final ScenarioType type() {
        return type;
    }

    @Override
    public final String title() {
        return title;
    }

    @Override
    public final SimulationResult simulate(CitySnapshot snapshot, ScenarioParameters parameters) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(parameters, "parameters");
        SimulationResult result = run(snapshot, parameters);
        if (result.impactScore() < 0 || result.impactScore() > 100) {
            throw new IllegalStateException(type + " produced an impact score outside 0-100");
        }
        return result;
    }

    /** Scenario-specific rules. Must not modify the snapshot. */
    protected abstract SimulationResult run(CitySnapshot snapshot, ScenarioParameters parameters);

    // ----- shared helpers ------------------------------------------------------------------

    protected static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    protected static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    protected static double pct(double ratio) {
        return round1(ratio * 100);
    }

    protected static SimulationResult.Metric metric(String label, double before, double after, String unit,
                                                    boolean higherIsWorse) {
        return new SimulationResult.Metric(label, round1(before), round1(after), unit, higherIsWorse);
    }

    /** A dispatchable unit with its estimated arrival time at a target zone. */
    protected record Candidate(ResourceState resource, double minutes) {
    }

    /**
     * Available units of a type ranked by estimated arrival time at the target zone
     * (ties broken by unit code, so the ranking is deterministic).
     */
    protected static List<Candidate> rankAvailable(CitySnapshot s, ResourceType type, ZoneState target,
                                                   double travelMultiplier) {
        List<Candidate> list = new ArrayList<>();
        for (ResourceState r : s.available(type)) {
            ZoneState from = s.zone(r.zoneId()).orElse(target);
            double minutes = ZoneGeometry.travelMinutes(from.distanceTo(target), s.baseResponseMinutes())
                    * travelMultiplier;
            list.add(new Candidate(r, round1(minutes)));
        }
        list.sort(Comparator.comparingDouble(Candidate::minutes).thenComparing(c -> c.resource().code()));
        return list;
    }

    /** Compares required units with available units of a type. */
    protected static ResourceNeed need(CitySnapshot s, ResourceType type, int required, String note) {
        int available = s.available(type).size();
        return new ResourceNeed(type, type.label(), required, available, Math.max(0, required - available), note);
    }

    protected static int totalDeficit(Collection<ResourceNeed> needs) {
        return needs.stream().mapToInt(ResourceNeed::deficit).sum();
    }

    /** Before/after traffic for the given roads, worst "after" first. */
    protected static List<RoadImpact> roadImpacts(Collection<RoadState> roads, TrafficModel after) {
        List<RoadImpact> list = new ArrayList<>();
        for (RoadState r : roads) {
            list.add(new RoadImpact(r.id(), r.name(), round1(r.ratio() * 100) / 100.0,
                    round1(after.ratio(r.id()) * 100) / 100.0, r.level(), after.level(r.id())));
        }
        list.sort(Comparator.comparingDouble(RoadImpact::afterRatio).reversed().thenComparing(RoadImpact::roadName));
        return list;
    }

    /** Number of roads that are HEAVY or SEVERE in the current snapshot. */
    protected static long congestedNow(Collection<RoadState> roads) {
        return roads.stream().filter(r -> r.level().isCongested()).count();
    }

    protected static String plural(long n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }
}
