package com.urbansync.simulation.scenarios;

import com.urbansync.model.IncidentCategory;
import com.urbansync.model.ResourceType;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.AbstractScenarioSimulator;
import com.urbansync.simulation.CitySnapshot;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * HEAVY_RAIN: flood risk per zone from rainfall and drainage capacity, with road capacity
 * loss, expected weather-related incidents and response-unit demand.
 */
public class HeavyRainSimulator extends AbstractScenarioSimulator {

    public HeavyRainSimulator() {
        super(ScenarioType.HEAVY_RAIN, "Heavy rain");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.integer("rainfallMm", "Total rainfall", 10, 400, 120, "mm", "Rain over the whole event."),
                ParameterSpec.integer("durationHours", "Duration", 1, 48, 6, "hours", "Length of the rain event."),
                ParameterSpec.zone("zoneId", "Zone", false, "Leave empty to simulate the whole city."));
    }

    /** Flood risk index 0-100 for a zone: storm load x (1.4 - drainage/100). */
    static double floodRisk(double rainfallMm, double durationHours, int drainageIndex) {
        double intensity = rainfallMm / durationHours;
        double load = rainfallMm * 0.35 + intensity * 1.2;
        return clamp(load * (1.4 - drainageIndex / 100.0), 0, 100);
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        int rainfall = p.getInt("rainfallMm");
        int hours = p.getInt("durationHours");
        Long zoneId = p.optionalLong("zoneId");
        List<ZoneState> targets = zoneId == null ? s.zones() : List.of(s.zone(zoneId).orElseThrow());

        Map<Long, Double> risk = new HashMap<>();
        for (ZoneState z : targets) {
            risk.put(z.id(), round1(floodRisk(rainfall, hours, z.drainageIndex())));
        }

        // Roads lose up to 45% of capacity in proportion to the worst flood risk of their zones.
        TrafficModel after = new TrafficModel(s);
        List<RoadState> affectedRoads = s.roads().stream()
                .filter(RoadState::isOpen)
                .filter(r -> risk.containsKey(r.fromZoneId()) || risk.containsKey(r.toZoneId()))
                .toList();
        for (RoadState r : affectedRoads) {
            double worst = Math.max(risk.getOrDefault(r.fromZoneId(), 0.0), risk.getOrDefault(r.toZoneId(), 0.0));
            after.scaleCapacity(r.id(), 1 - worst / 100 * 0.45);
        }

        double expectedIncidentsRaw = 0;
        long peopleAtRisk = 0;
        int utilityRequired = 0;
        int supportRequired = 0;
        List<AffectedZone> zones = new ArrayList<>();
        for (ZoneState z : targets) {
            double r = risk.get(z.id());
            expectedIncidentsRaw += z.population() / 100_000.0 * r / 100 * 6;
            if (r >= 50) {
                peopleAtRisk += z.population();
                supportRequired++;
            }
            if (r >= 25) {
                utilityRequired += (int) Math.ceil(r / 50);
            }
            zones.add(new AffectedZone(z.id(), z.name(), RiskLevel.fromScore(r),
                    String.format("Flood risk %.0f/100 (drainage index %d).", r, z.drainageIndex())));
        }
        zones.sort(Comparator.comparing((AffectedZone a) -> -risk.get(a.zoneId())).thenComparing(AffectedZone::zoneName));
        int expectedIncidents = (int) Math.round(expectedIncidentsRaw);

        List<ResourceNeed> needs = List.of(
                need(s, ResourceType.UTILITY_TEAM, utilityRequired, "Pumping and drain clearing (1 team per 50 risk points, zones at risk 25+)"),
                need(s, ResourceType.EMERGENCY_SUPPORT, supportRequired, "One unit per zone with risk of 50 or more"),
                need(s, ResourceType.AMBULANCE, (int) Math.ceil(expectedIncidents / 3.0),
                        "One ambulance per three expected incidents"));
        int deficit = totalDeficit(needs);

        double avgRisk = risk.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double maxRisk = risk.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        long congestedBefore = congestedNow(affectedRoads);
        long congestedAfter = after.congestedCount(affectedRoads);

        double impact = round1(clamp(avgRisk * 0.6 + Math.min(25, deficit * 3) + Math.max(0, congestedAfter - congestedBefore) * 2
                + (maxRisk >= 75 ? 10 : 0), 0, 100));

        List<String> recs = new ArrayList<>();
        zones.stream().limit(2).filter(z -> risk.get(z.zoneId()) >= 25).forEach(z -> recs.add(String.format(
                "Pre-position drainage and utility teams in %s (flood risk %.0f/100).", z.zoneName(),
                risk.get(z.zoneId()))));
        if (needs.get(0).deficit() > 0) {
            recs.add("Utility teams are short by " + needs.get(0).deficit()
                    + ": defer non-urgent maintenance and arrange contractor pumps in advance.");
        }
        String highRiskZones = zones.stream().filter(z -> risk.get(z.zoneId()) >= 50).map(AffectedZone::zoneName)
                .collect(Collectors.joining(", "));
        if (!highRiskZones.isEmpty()) {
            recs.add("Issue a public weather alert for " + highRiskZones
                    + " advising residents to avoid underpasses and low-lying roads.");
        }
        List<String> slowRoads = affectedRoads.stream().filter(r -> after.level(r.id()).isCongested()
                && !r.level().isCongested()).map(RoadState::name).limit(4).toList();
        if (!slowRoads.isEmpty()) {
            recs.add("Expect new congestion on " + String.join(", ", slowRoads)
                    + "; prepare diversions around flood-prone stretches.");
        }
        long floods = s.activeIncidents().stream().filter(i -> i.category() == IncidentCategory.FLOOD).count();
        if (floods > 0) {
            recs.add(plural(floods, "flood incident") + " already active: resolve or staff them before the event.");
        }
        if (recs.isEmpty()) {
            recs.add("Drainage capacity is sufficient for this event; continue normal monitoring.");
        }

        List<SimulationResult.Metric> metrics = List.of(
                metric("Average flood risk index", 0, avgRisk, "/100", true),
                metric("Congested roads (heavy or severe)", congestedBefore, congestedAfter, "roads", true),
                metric("Expected weather-related incidents", 0, expectedIncidents, "incidents", true),
                metric("Residents in high-risk zones", 0, peopleAtRisk, "people", true),
                metric("Response units short", 0, deficit, "units", true));

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("rainfallMm", rainfall);
        params.put("durationHours", hours);
        params.put("zone", zoneId == null ? "Citywide" : targets.get(0).name());
        if (zoneId != null) {
            params.put("zoneId", zoneId);
        }

        String target = zoneId == null ? "Citywide" : targets.get(0).name();
        String summary = String.format("%d mm of rain over %d h gives an average flood risk of %.0f/100 (max %.0f) "
                        + "and about %s.", rainfall, hours, avgRisk, maxRisk,
                plural(expectedIncidents, "weather-related incident"));

        return new SimulationResult(type(), title(), target, summary, impact, RiskLevel.fromScore(impact), metrics,
                zones, roadImpacts(affectedRoads, after), needs, recs, List.of(
                "Storm load = 0.35 x rainfall (mm) + 1.2 x intensity (mm/h).",
                "Flood risk = storm load x (1.4 - drainage index / 100), capped to 0-100.",
                "Roads lose up to 45% of capacity in proportion to the higher flood risk of their two zones.",
                "Expected incidents = 6 per 100,000 residents at a flood risk of 100, scaled linearly.",
                "Resource availability is the number of units currently AVAILABLE across the city."),
                params);
    }
}
