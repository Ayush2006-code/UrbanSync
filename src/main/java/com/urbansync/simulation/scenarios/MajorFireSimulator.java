package com.urbansync.simulation.scenarios;

import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.AbstractScenarioSimulator;
import com.urbansync.simulation.CitySnapshot;
import com.urbansync.simulation.CitySnapshot.ResourceState;
import com.urbansync.simulation.CitySnapshot.RoadState;
import com.urbansync.simulation.CitySnapshot.ZoneState;
import com.urbansync.simulation.ParameterSpec;
import com.urbansync.simulation.RiskLevel;
import com.urbansync.simulation.ScenarioParameters;
import com.urbansync.simulation.SimulationResult;
import com.urbansync.simulation.SimulationResult.AffectedZone;
import com.urbansync.simulation.SimulationResult.ResourceNeed;
import com.urbansync.simulation.TrafficModel;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MAJOR_FIRE: estimates the response a fire of a given intensity needs, which available
 * units would arrive first, the reserve left for the rest of the city and the traffic
 * effect of restricting roads around the fire.
 */
public class MajorFireSimulator extends AbstractScenarioSimulator {

    /** Target arrival window used to judge the response. */
    static final double GOLDEN_WINDOW_MIN = 15;

    public MajorFireSimulator() {
        super(ScenarioType.MAJOR_FIRE, "Major fire");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.zone("zoneId", "Zone", true, "Where the fire breaks out."),
                ParameterSpec.integer("intensity", "Fire intensity", 1, 5, 3, "level",
                        "1 = single building, 5 = multi-block conflagration."));
    }

    /** Units required per type for a given intensity. */
    static Map<ResourceType, Integer> requirements(int intensity) {
        Map<ResourceType, Integer> req = new EnumMap<>(ResourceType.class);
        req.put(ResourceType.FIRE_ENGINE, intensity + 1);
        req.put(ResourceType.AMBULANCE, intensity);
        req.put(ResourceType.POLICE_UNIT, 1 + intensity / 2);
        req.put(ResourceType.EMERGENCY_SUPPORT, intensity >= 5 ? 2 : intensity >= 3 ? 1 : 0);
        return req;
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        ZoneState zone = s.zone(p.getLong("zoneId")).orElseThrow();
        int intensity = p.getInt("intensity");

        // Roads around the fire are restricted: internal roads always, connecting roads from intensity 3.
        TrafficModel before = new TrafficModel(s);
        TrafficModel after = new TrafficModel(s);
        List<RoadState> nearby = s.roadsTouching(zone.id()).stream().filter(RoadState::isOpen).toList();
        for (RoadState r : nearby) {
            boolean internal = r.fromZoneId() == r.toZoneId();
            if (internal || intensity >= 3) {
                after.scaleCapacity(r.id(), RoadEnums.Status.RESTRICTED.capacityFactor());
            }
        }

        double multiplierBefore = before.travelMultiplier(zone.id());
        double multiplierAfter = after.travelMultiplier(zone.id());

        List<ResourceNeed> needs = new ArrayList<>();
        List<String> dispatchPlan = new ArrayList<>();
        double firstEngineBefore = Double.NaN;
        double firstEngineAfter = Double.NaN;
        int withinWindow = 0;
        int dispatched = 0;
        for (Map.Entry<ResourceType, Integer> e : requirements(intensity).entrySet()) {
            ResourceType type = e.getKey();
            int required = e.getValue();
            if (required == 0) {
                continue;
            }
            List<Candidate> ranked = rankAvailable(s, type, zone, multiplierAfter);
            List<Candidate> chosen = ranked.subList(0, Math.min(required, ranked.size()));
            dispatched += chosen.size();
            withinWindow += (int) chosen.stream().filter(c -> c.minutes() <= GOLDEN_WINDOW_MIN).count();
            if (type == ResourceType.FIRE_ENGINE && !chosen.isEmpty()) {
                firstEngineAfter = chosen.get(0).minutes();
                firstEngineBefore = rankAvailable(s, type, zone, multiplierBefore).get(0).minutes();
            }
            if (!chosen.isEmpty()) {
                dispatchPlan.add(type.label() + ": " + chosen.stream()
                        .map(c -> String.format("%s (~%.0f min)", c.resource().code(), c.minutes()))
                        .collect(Collectors.joining(", ")));
            }
            needs.add(need(s, type, required, chosen.isEmpty() ? "No unit available"
                    : String.format("Nearest unit ~%.0f min away", chosen.get(0).minutes())));
        }
        int deficit = totalDeficit(needs);
        int enginesAvailable = s.available(ResourceType.FIRE_ENGINE).size();
        int enginesRequired = intensity + 1;
        int engineReserve = Math.max(0, enginesAvailable - enginesRequired);
        int ambulancesAvailable = s.available(ResourceType.AMBULANCE).size();
        int ambulanceReserve = Math.max(0, ambulancesAvailable - intensity);

        long peopleAffected = Math.min(zone.population(), (long) intensity * intensity * 150);
        long congestedBefore = congestedNow(nearby);
        long congestedAfter = after.congestedCount(nearby);

        double arrivalPenalty = Double.isNaN(firstEngineAfter) ? 25 : Math.max(0, firstEngineAfter - 10) * 1.5;
        double impact = round1(clamp(intensity * 10 + deficit * 6 + arrivalPenalty
                + Math.min(10, zone.criticalFacilities() * 0.7) + (engineReserve == 0 ? 8 : 0), 0, 100));

        List<String> recs = new ArrayList<>();
        if (!dispatchPlan.isEmpty()) {
            recs.add("Suggested dispatch — " + String.join("; ", dispatchPlan) + ".");
        }
        for (ResourceNeed n : needs) {
            if (n.deficit() > 0) {
                List<String> inMaintenance = s.resources().stream()
                        .filter(r -> r.type() == n.type() && r.status() == ResourceStatus.MAINTENANCE)
                        .map(ResourceState::code).toList();
                recs.add(String.format("Request mutual aid: %d more %s(s) needed than are available%s.",
                        n.deficit(), n.label().toLowerCase(),
                        inMaintenance.isEmpty() ? "" : " (units in maintenance: " + String.join(", ", inMaintenance) + ")"));
            }
        }
        if (engineReserve == 0) {
            recs.add("No fire engine would remain in reserve for the rest of the city; place neighbouring "
                    + "services on standby.");
        }
        if (!nearby.isEmpty()) {
            recs.add("Restrict " + nearby.stream().map(RoadState::name).limit(4).collect(Collectors.joining(", "))
                    + " and keep one lane as an emergency access corridor.");
        }
        if (zone.criticalFacilities() >= 10) {
            recs.add("Notify the " + zone.criticalFacilities() + " critical facilities in " + zone.name()
                    + " to prepare for possible evacuation.");
        }
        long existing = s.countIncidentsInZone(zone.id());
        if (existing > 0) {
            recs.add(plural(existing, "incident") + " already active in " + zone.name()
                    + " will compete for the same units.");
        }

        List<SimulationResult.Metric> metrics = new ArrayList<>(List.of(
                metric("Fire engines available in the city", enginesAvailable, engineReserve, "units", false),
                metric("Ambulances available in the city", ambulancesAvailable, ambulanceReserve, "units", false),
                metric("Average congestion around " + zone.name(), before.averageRatioAround(zone.id()) * 100,
                        after.averageRatioAround(zone.id()) * 100, "%", true),
                metric("Congested roads around the zone", congestedBefore, congestedAfter, "roads", true),
                metric("Residents directly affected", 0, peopleAffected, "people", true)));
        if (!Double.isNaN(firstEngineAfter)) {
            metrics.add(2, metric("First fire engine arrival", firstEngineBefore, firstEngineAfter, "min", true));
        }

        List<AffectedZone> zones = List.of(new AffectedZone(zone.id(), zone.name(), RiskLevel.fromScore(impact),
                String.format("%d of %d dispatched units arrive within %.0f minutes.", withinWindow, dispatched,
                        GOLDEN_WINDOW_MIN)));

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("zoneId", zone.id());
        params.put("zone", zone.name());
        params.put("intensity", intensity);

        String summary = String.format("An intensity-%d fire in %s needs %d response units; %s, and %s.",
                intensity, zone.name(), requirements(intensity).values().stream().mapToInt(Integer::intValue).sum(),
                deficit == 0 ? "all can be covered from available units" : deficit + " cannot be covered",
                Double.isNaN(firstEngineAfter) ? "no fire engine is available"
                        : String.format("the first engine arrives in about %.0f minutes", firstEngineAfter));

        return new SimulationResult(type(), title(), zone.name(), summary, impact, RiskLevel.fromScore(impact),
                metrics, zones, roadImpacts(nearby, after), needs, recs, List.of(
                "Required units: fire engines = intensity + 1; ambulances = intensity; police = 1 + intensity / 2; "
                        + "emergency support = 1 from intensity 3, 2 at intensity 5.",
                "Only units with status AVAILABLE are dispatched, nearest first (schematic distance).",
                "Travel time = 0.5 x base response time + 0.25 min per schematic unit, multiplied by the zone's "
                        + "congestion factor.",
                "Internal roads of the zone are restricted to 60% capacity; connecting roads too from intensity 3.",
                "Residents directly affected = intensity² x 150, capped at the zone population."),
                params);
    }
}
