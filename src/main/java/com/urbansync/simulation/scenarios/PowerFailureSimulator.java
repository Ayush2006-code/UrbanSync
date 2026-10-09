package com.urbansync.simulation.scenarios;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * POWER_FAILURE: a zone loses grid power. Estimates residents affected, critical
 * facilities without backup (immediately and after backup runs out), traffic-signal
 * outages and repair-crew demand.
 */
public class PowerFailureSimulator extends AbstractScenarioSimulator {

    /** Backup generators are assumed to run up to 12 hours at a power-backup index of 100. */
    static final double MAX_BACKUP_HOURS = 12;
    /** Capacity factor of roads whose traffic signals are dark. */
    static final double SIGNAL_OUTAGE_FACTOR = 0.75;

    public PowerFailureSimulator() {
        super(ScenarioType.POWER_FAILURE, "Power failure");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.zone("zoneId", "Zone", true, "The zone that loses power."),
                ParameterSpec.integer("durationHours", "Outage duration", 1, 72, 8, "hours", "Expected outage length."));
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        ZoneState zone = s.zone(p.getLong("zoneId")).orElseThrow();
        int hours = p.getInt("durationHours");

        double backupShare = zone.powerBackupIndex() / 100.0;
        double backupHours = backupShare * MAX_BACKUP_HOURS;
        int withoutBackup = (int) Math.round(zone.criticalFacilities() * (1 - backupShare));
        int withoutPowerAtEnd = hours > backupHours ? zone.criticalFacilities() : withoutBackup;

        TrafficModel before = new TrafficModel(s);
        TrafficModel after = new TrafficModel(s);
        List<RoadState> roads = s.roadsTouching(zone.id()).stream().filter(RoadState::isOpen).toList();
        for (RoadState r : roads) {
            after.scaleCapacity(r.id(), SIGNAL_OUTAGE_FACTOR);
        }
        long congestedBefore = congestedNow(roads);
        long congestedAfter = after.congestedCount(roads);
        int majorRoads = (int) roads.stream().filter(r -> r.type().isMajor()).count();

        List<ResourceNeed> needs = List.of(
                need(s, ResourceType.UTILITY_TEAM, (int) Math.ceil(hours / 6.0) + (zone.population() > 100_000 ? 1 : 0),
                        "One crew per 6 hours of outage, +1 for zones above 100,000 residents"),
                need(s, ResourceType.POLICE_UNIT, Math.min(4, majorRoads), "Manual traffic control at major junctions"),
                need(s, ResourceType.EMERGENCY_SUPPORT, hours >= 12 ? 1 : 0, "Welfare checks during long outages"));
        int deficit = totalDeficit(needs);
        long expectedComplaints = Math.round(zone.population() / 1000.0 * Math.min(1, hours / 12.0) * 0.8);

        double impact = round1(clamp(30 * (1 - backupShare) + Math.min(25, hours * 2.0)
                + Math.max(0, congestedAfter - congestedBefore) * 5 + deficit * 6
                + Math.min(15, zone.population() / 10_000.0), 0, 100));

        List<String> recs = new ArrayList<>();
        if (withoutBackup > 0) {
            recs.add("Send mobile generators to the " + withoutBackup
                    + (withoutBackup == 1 ? " critical facility" : " critical facilities")
                    + " in " + zone.name() + " without backup power.");
        }
        if (hours > backupHours) {
            recs.add(String.format("Backup power lasts about %.0f h, less than the %d h outage: arrange fuel "
                    + "deliveries before hour %.0f.", backupHours, hours, Math.max(1, backupHours - 1)));
        }
        if (majorRoads > 0) {
            recs.add("Deploy police for manual traffic control on " + plural(majorRoads, "major road")
                    + " with dark signals.");
        }
        if (needs.get(0).deficit() > 0) {
            recs.add("Utility crews are short by " + needs.get(0).deficit() + "; request support from the power utility.");
        }
        recs.add("Publish a public alert for " + zone.name() + " with the expected restoration time.");

        List<SimulationResult.Metric> metrics = List.of(
                metric("Residents without power", 0, zone.population(), "people", true),
                metric("Critical facilities without power (start)", 0, withoutBackup, "facilities", true),
                metric("Critical facilities without power (end)", 0, withoutPowerAtEnd, "facilities", true),
                metric("Congested roads in the zone", congestedBefore, congestedAfter, "roads", true),
                metric("Average congestion around " + zone.name(), before.averageRatioAround(zone.id()) * 100,
                        after.averageRatioAround(zone.id()) * 100, "%", true),
                metric("Open complaints (city)", s.openComplaints(), s.openComplaints() + expectedComplaints,
                        "complaints", true));

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("zoneId", zone.id());
        params.put("zone", zone.name());
        params.put("durationHours", hours);

        String summary = String.format("A %d h outage in %s affects %,d residents; %d of %d critical facilities "
                        + "lack backup and %d would be without power by the end.", hours, zone.name(),
                zone.population(), withoutBackup, zone.criticalFacilities(), withoutPowerAtEnd);

        return new SimulationResult(type(), title(), zone.name(), summary, impact, RiskLevel.fromScore(impact),
                metrics, List.of(new AffectedZone(zone.id(), zone.name(), RiskLevel.fromScore(impact),
                String.format("Power backup index %d; backup lasts about %.0f h.", zone.powerBackupIndex(), backupHours))),
                roadImpacts(roads, after), needs, recs, List.of(
                "Facilities without backup = critical facilities x (1 - power backup index / 100).",
                "Backup lasts power backup index / 100 x 12 hours; after that all critical facilities lose power.",
                "Roads touching the zone lose 25% of capacity while traffic signals are dark.",
                "Expected complaints = 0.8 per 1,000 residents for a 12-hour outage, scaled for shorter outages.",
                "Resource availability is the number of units currently AVAILABLE across the city."),
                params);
    }
}
