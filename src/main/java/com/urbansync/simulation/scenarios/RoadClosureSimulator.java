package com.urbansync.simulation.scenarios;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.ScenarioType;
import com.urbansync.model.TrafficLevel;
import com.urbansync.simulation.AbstractScenarioSimulator;
import com.urbansync.simulation.CitySnapshot;
import com.urbansync.simulation.CitySnapshot.RoadState;
import com.urbansync.simulation.CitySnapshot.ZoneState;
import com.urbansync.simulation.ParameterSpec;
import com.urbansync.simulation.RiskLevel;
import com.urbansync.simulation.ScenarioParameters;
import com.urbansync.simulation.SimulationResult;
import com.urbansync.simulation.SimulationResult.AffectedZone;
import com.urbansync.simulation.TrafficModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ROAD_CLOSURE: closes one road and diverts its traffic onto the roads that share one of
 * its zones, then estimates congestion, delay and emergency response impact.
 */
public class RoadClosureSimulator extends AbstractScenarioSimulator {

    public RoadClosureSimulator() {
        super(ScenarioType.ROAD_CLOSURE, "Road closure");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.road("roadId", "Road to close", "The road that would be closed."),
                ParameterSpec.integer("durationHours", "Closure duration", 1, 72, 6, "hours",
                        "How long the road would stay closed."));
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        RoadState target = s.road(p.getLong("roadId")).orElseThrow();
        int hours = p.getInt("durationHours");
        if (!target.isOpen()) {
            throw ValidationException.forField("roadId", target.name() + " is already closed.");
        }

        List<RoadState> alternatives = s.roads().stream()
                .filter(r -> r.id() != target.id() && r.isOpen()
                        && (r.touches(target.fromZoneId()) || r.touches(target.toZoneId())))
                .toList();

        TrafficModel after = new TrafficModel(s);
        double displaced = after.close(target.id());
        after.redistribute(displaced, alternatives);

        double beforeAvg = new TrafficModel(s).averageRatio(alternatives);
        double afterAvg = after.averageRatio(alternatives);
        List<RoadState> corridorWithTarget = new ArrayList<>(alternatives);
        corridorWithTarget.add(target);
        long congestedBefore = congestedNow(corridorWithTarget);
        long congestedAfter = after.congestedCount(alternatives);
        long severeBefore = alternatives.stream().filter(r -> r.level() == TrafficLevel.SEVERE).count();
        long severeAfter = alternatives.stream().filter(r -> after.level(r.id()) == TrafficLevel.SEVERE).count();

        ZoneState fromZone = s.zone(target.fromZoneId()).orElseThrow();
        TrafficModel before = new TrafficModel(s);
        double responseBefore = s.baseResponseMinutes() * before.travelMultiplier(fromZone.id());
        double responseAfter = s.baseResponseMinutes() * after.travelMultiplier(fromZone.id())
                + (alternatives.isEmpty() ? 6 : 0);

        double extraMinutesPerVehicle = 4 + 12 * Math.max(0, afterAvg - 0.85);
        double vehicleHours = displaced * hours * extraMinutesPerVehicle / 60.0;

        double impact = clamp((afterAvg - beforeAvg) * 100 + Math.max(0, severeAfter - severeBefore) * 5
                + Math.min(20, vehicleHours / 200) + (target.type().isMajor() ? 8 : 0)
                + (alternatives.isEmpty() ? 25 : 0), 0, 100);
        impact = round1(impact);

        // Affected zones: the closed road's zones, plus zones of alternatives pushed to SEVERE.
        Set<Long> zoneIds = new LinkedHashSet<>(List.of(target.fromZoneId(), target.toZoneId()));
        for (RoadState r : alternatives) {
            if (after.level(r.id()) == TrafficLevel.SEVERE) {
                zoneIds.add(r.fromZoneId());
                zoneIds.add(r.toZoneId());
            }
        }
        List<AffectedZone> zones = new ArrayList<>();
        for (long zid : zoneIds) {
            ZoneState z = s.zone(zid).orElseThrow();
            double zoneAfter = after.averageRatioAround(zid);
            zones.add(new AffectedZone(zid, z.name(), RiskLevel.fromScore(clamp((zoneAfter - 0.5) * 200, 0, 100)),
                    String.format("Average congestion around the zone rises from %.0f%% to %.0f%%.",
                            before.averageRatioAround(zid) * 100, zoneAfter * 100)));
        }

        List<String> recs = new ArrayList<>();
        alternatives.stream()
                .filter(r -> after.level(r.id()) == TrafficLevel.SEVERE)
                .sorted((a, b) -> Double.compare(after.ratio(b.id()), after.ratio(a.id())))
                .limit(3)
                .forEach(r -> recs.add(String.format("Deploy traffic marshals and retime signals on %s "
                        + "(projected %.0f%% of capacity).", r.name(), after.ratio(r.id()) * 100)));
        if (alternatives.isEmpty()) {
            recs.add("No connected alternative route exists: keep one lane open or provide a managed diversion.");
        }
        if (target.type().isMajor() && hours >= 4) {
            recs.add("Schedule the closure outside peak periods where possible; this projection uses the latest "
                    + "recorded (current) volumes.");
        }
        long incidentsNearby = s.activeIncidents().stream()
                .filter(i -> i.zoneId() == target.fromZoneId() || i.zoneId() == target.toZoneId()).count();
        if (incidentsNearby > 0) {
            recs.add("Keep an emergency corridor open: " + plural(incidentsNearby, "active incident")
                    + " in the affected zones.");
        }
        if (responseAfter - responseBefore >= 2) {
            recs.add(String.format("Pre-position an ambulance on the far side of the closure; estimated "
                    + "response time in %s rises by %.1f minutes.", fromZone.name(), responseAfter - responseBefore));
        }
        recs.add("Publish a public traffic alert with the diversion route before the closure starts.");

        List<SimulationResult.Metric> metrics = List.of(
                metric("Average congestion on alternative routes", beforeAvg * 100, afterAvg * 100, "%", true),
                metric("Congested roads (heavy or severe)", congestedBefore, congestedAfter, "roads", true),
                metric("Estimated emergency response time in " + fromZone.name(), responseBefore, responseAfter,
                        "min", true),
                metric("Diverted traffic", 0, displaced, "veh/h", true),
                metric("Additional delay over the closure", 0, vehicleHours, "vehicle-hours", true));

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("roadId", target.id());
        params.put("road", target.name());
        params.put("durationHours", hours);

        String summary = String.format("Closing %s for %d h diverts %.0f veh/h onto %s; average congestion on "
                        + "those routes moves from %.0f%% to %.0f%%.", target.name(), hours, displaced,
                plural(alternatives.size(), "connected road"), beforeAvg * 100, afterAvg * 100);

        return new SimulationResult(type(), title(), target.name(), summary, impact, RiskLevel.fromScore(impact),
                metrics, zones, roadImpacts(alternatives, after), List.of(), recs, List.of(
                "All traffic from the closed road diverts to open roads sharing one of its zones, in proportion "
                        + "to their spare capacity; any overflow is spread in proportion to capacity.",
                "Volumes are the latest recorded values and stay constant during the closure (no demand reduction).",
                "Emergency travel time grows by 1.5% for each percentage point of average congestion above 60% "
                        + "around the zone; +6 minutes when no alternative route exists.",
                "Delay per diverted vehicle = 4 minutes + 12 minutes x (average congestion above 85%).",
                "Traffic levels use the platform definitions: heavy from 70%, severe from 85% of capacity."),
                params);
    }
}
