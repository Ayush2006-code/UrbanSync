package com.urbansync.simulation.scenarios;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.ResourceType;
import com.urbansync.model.RoadEnums;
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
import com.urbansync.simulation.SimulationResult.ResourceNeed;
import com.urbansync.simulation.TrafficModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MAJOR_ACCIDENT: a serious crash blocks lanes on one road. Estimates casualty-driven
 * unit demand, the nearest ambulance, lane capacity loss, spill-over congestion on
 * connected roads and clearance time.
 */
public class MajorAccidentSimulator extends AbstractScenarioSimulator {

    public MajorAccidentSimulator() {
        super(ScenarioType.MAJOR_ACCIDENT, "Major accident");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.road("roadId", "Road", "Where the accident happens."),
                ParameterSpec.integer("casualties", "Casualties", 0, 100, 6, "people", "People needing medical care."),
                ParameterSpec.integer("lanesBlocked", "Lanes blocked", 1, 12, 2, "lanes",
                        "Cannot exceed the road's lane count."));
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        RoadState road = s.road(p.getLong("roadId")).orElseThrow();
        int casualties = p.getInt("casualties");
        int blocked = p.getInt("lanesBlocked");
        if (!road.isOpen()) {
            throw ValidationException.forField("roadId", road.name() + " is closed; choose an open road.");
        }
        if (blocked > road.lanes()) {
            throw ValidationException.forField("lanesBlocked", road.name() + " has only " + road.lanes() + " lanes.");
        }

        double remainingShare = (road.lanes() - blocked) / (double) road.lanes();
        List<RoadState> connected = s.roads().stream()
                .filter(r -> r.id() != road.id() && r.isOpen()
                        && (r.touches(road.fromZoneId()) || r.touches(road.toZoneId())))
                .toList();

        TrafficModel before = new TrafficModel(s);
        TrafficModel after = new TrafficModel(s);
        double displaced;
        if (remainingShare == 0) {
            displaced = after.close(road.id());
        } else {
            after.scaleCapacity(road.id(), remainingShare);
            double keep = Math.min(after.volume(road.id()), after.capacity(road.id()) * 0.95);
            displaced = after.volume(road.id()) - keep;
            after.setVolume(road.id(), keep);
        }
        after.redistribute(displaced, connected);

        List<RoadState> corridor = new ArrayList<>(connected);
        corridor.add(0, road);
        long severeBefore = corridor.stream().filter(r -> r.level() == TrafficLevel.SEVERE).count();
        long severeAfter = corridor.stream().filter(r -> after.level(r.id()) == TrafficLevel.SEVERE).count();

        ZoneState zone = s.zone(road.fromZoneId()).orElseThrow();
        List<Candidate> ambulances = rankAvailable(s, ResourceType.AMBULANCE, zone, after.travelMultiplier(zone.id()));
        List<Candidate> ambulancesNormal = rankAvailable(s, ResourceType.AMBULANCE, zone, before.travelMultiplier(zone.id()));

        int ambulancesRequired = casualties == 0 ? 0 : (int) Math.ceil(casualties / 2.0);
        List<ResourceNeed> needs = new ArrayList<>(List.of(
                need(s, ResourceType.AMBULANCE, ambulancesRequired, "One ambulance per two casualties"),
                need(s, ResourceType.POLICE_UNIT, 2 + (road.type() == RoadEnums.Type.HIGHWAY ? 1 : 0),
                        "Scene protection and diversion"),
                need(s, ResourceType.UTILITY_TEAM, 1, "Debris removal and road recovery")));
        if (casualties >= 10) {
            needs.add(need(s, ResourceType.FIRE_ENGINE, 1, "Extrication of trapped occupants"));
        }
        if (casualties >= 15) {
            needs.add(need(s, ResourceType.EMERGENCY_SUPPORT, 1, "Mass-casualty triage support"));
        }
        int deficit = totalDeficit(needs);
        int clearanceMinutes = 30 + casualties * 5 + blocked * 15;

        double impact = round1(clamp(Math.min(40, casualties * 3) + (1 - remainingShare) * 25
                + Math.max(0, severeAfter - severeBefore) * 6 + deficit * 8 + (clearanceMinutes > 120 ? 10 : 0), 0, 100));

        List<String> recs = new ArrayList<>();
        if (!ambulances.isEmpty() && ambulancesRequired > 0) {
            recs.add("Dispatch " + ambulances.stream().limit(ambulancesRequired)
                    .map(c -> String.format("%s (~%.0f min)", c.resource().code(), c.minutes()))
                    .reduce((a, b) -> a + ", " + b).orElse("") + ".");
        }
        if (needs.get(0).deficit() > 0) {
            recs.add("Ambulances are short by " + needs.get(0).deficit()
                    + ": alert hospitals and request private ambulance support.");
        }
        connected.stream().filter(r -> after.level(r.id()) == TrafficLevel.SEVERE).limit(3)
                .forEach(r -> recs.add(String.format("Signal diversions via %s will be near capacity (%.0f%%); "
                        + "post police at its junctions.", r.name(), after.ratio(r.id()) * 100)));
        recs.add(String.format("Plan for about %d minutes to clear the scene and reopen all lanes.", clearanceMinutes));
        recs.add("Publish a public traffic alert for " + road.name() + " with the diversion route.");

        List<SimulationResult.Metric> metrics = new ArrayList<>(List.of(
                metric(road.name() + " congestion", before.ratio(road.id()) * 100, after.ratio(road.id()) * 100, "%", true),
                metric("Average congestion on connected roads", before.averageRatio(connected) * 100,
                        after.averageRatio(connected) * 100, "%", true),
                metric("Severely congested roads", severeBefore, severeAfter, "roads", true),
                metric("Ambulances available in the city", s.available(ResourceType.AMBULANCE).size(),
                        Math.max(0, s.available(ResourceType.AMBULANCE).size() - ambulancesRequired), "units", false)));
        if (!ambulances.isEmpty()) {
            metrics.add(2, metric("First ambulance arrival", ambulancesNormal.get(0).minutes(),
                    ambulances.get(0).minutes(), "min", true));
        }

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("roadId", road.id());
        params.put("road", road.name());
        params.put("casualties", casualties);
        params.put("lanesBlocked", blocked);

        String summary = String.format("A crash blocking %d of %d lanes on %s with %s needs %s and diverts "
                        + "%.0f veh/h; clearance takes about %d minutes.", blocked, road.lanes(), road.name(),
                casualties == 1 ? "1 casualty" : casualties + " casualties",
                plural(needs.stream().mapToInt(ResourceNeed::required).sum(), "response unit"), displaced,
                clearanceMinutes);

        List<AffectedZone> zones = new ArrayList<>();
        zones.add(new AffectedZone(zone.id(), zone.name(), RiskLevel.fromScore(impact),
                String.format("Accident site; congestion around the zone %.0f%% → %.0f%%.",
                        before.averageRatioAround(zone.id()) * 100, after.averageRatioAround(zone.id()) * 100)));
        if (road.toZoneId() != road.fromZoneId()) {
            ZoneState other = s.zone(road.toZoneId()).orElseThrow();
            zones.add(new AffectedZone(other.id(), other.name(), RiskLevel.fromScore(impact * 0.7),
                    String.format("Connected zone; congestion %.0f%% → %.0f%%.",
                            before.averageRatioAround(other.id()) * 100, after.averageRatioAround(other.id()) * 100)));
        }

        return new SimulationResult(type(), title(), road.name(), summary, impact, RiskLevel.fromScore(impact),
                metrics, zones, roadImpacts(corridor, after), needs, recs, List.of(
                "Road capacity falls in proportion to the lanes blocked; traffic above 95% of the remaining "
                        + "capacity diverts to connected roads (by spare capacity).",
                "Ambulances: one per two casualties. Police: two, three on highways. A fire engine from 10 casualties "
                        + "and an emergency support unit from 15.",
                "Clearance time = 30 min + 5 min per casualty + 15 min per blocked lane.",
                "Arrival times use schematic distances and the congestion factor around the accident zone."),
                params);
    }
}
