package com.urbansync.simulation.scenarios;

import com.urbansync.model.ResourceType;
import com.urbansync.model.ScenarioType;
import com.urbansync.simulation.AbstractScenarioSimulator;
import com.urbansync.simulation.CitySnapshot;
import com.urbansync.simulation.CitySnapshot.ZoneState;
import com.urbansync.simulation.ParameterSpec;
import com.urbansync.simulation.RiskLevel;
import com.urbansync.simulation.ScenarioParameters;
import com.urbansync.simulation.SimulationResult;
import com.urbansync.simulation.SimulationResult.AffectedZone;
import com.urbansync.simulation.SimulationResult.ResourceNeed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * WATER_SHORTAGE: bulk supply is reduced for a number of days. Compares each zone's
 * stored water with the daily deficit to estimate reserve coverage, unmet demand and
 * the tanker effort needed.
 */
public class WaterShortageSimulator extends AbstractScenarioSimulator {

    static final double TANKER_KL = 12;
    static final int TRIPS_PER_TEAM_PER_DAY = 40;
    /** Share of unmet demand supplied by tanker (drinking water and critical facilities). */
    static final double TANKER_SHARE = 0.10;

    public WaterShortageSimulator() {
        super(ScenarioType.WATER_SHORTAGE, "Water shortage");
    }

    @Override
    public List<ParameterSpec> parameters() {
        return List.of(
                ParameterSpec.integer("supplyReductionPct", "Supply reduction", 5, 90, 40, "%",
                        "Share of normal daily supply that is lost."),
                ParameterSpec.integer("durationDays", "Duration", 1, 30, 5, "days", "How long the reduction lasts."),
                ParameterSpec.zone("zoneId", "Zone", false, "Leave empty to simulate the whole city."));
    }

    /** Per-zone result of the water balance. */
    record ZoneBalance(ZoneState zone, double dailyDeficitMl, double coverDays, double unmetMl, double demandMetPct) {
    }

    static ZoneBalance balance(ZoneState z, int reductionPct, int days) {
        double dailyDeficit = z.waterDemandMld() * reductionPct / 100.0;
        double cover = dailyDeficit <= 0 ? Double.POSITIVE_INFINITY : z.waterStorageMl() / dailyDeficit;
        double unmet = Math.max(0, dailyDeficit * days - z.waterStorageMl());
        double demandMet = 100 - unmet / (z.waterDemandMld() * days) * 100;
        return new ZoneBalance(z, dailyDeficit, cover, unmet, demandMet);
    }

    static RiskLevel level(double coverDays, int days) {
        if (coverDays >= days * 1.5) {
            return RiskLevel.LOW;
        }
        if (coverDays >= days) {
            return RiskLevel.MODERATE;
        }
        if (coverDays >= days * 0.5) {
            return RiskLevel.HIGH;
        }
        return RiskLevel.SEVERE;
    }

    @Override
    protected SimulationResult run(CitySnapshot s, ScenarioParameters p) {
        int reduction = p.getInt("supplyReductionPct");
        int days = p.getInt("durationDays");
        Long zoneId = p.optionalLong("zoneId");
        List<ZoneState> targets = zoneId == null ? s.zones() : List.of(s.zone(zoneId).orElseThrow());

        List<ZoneBalance> balances = new ArrayList<>(targets.stream().map(z -> balance(z, reduction, days)).toList());
        balances.sort(Comparator.comparingDouble(ZoneBalance::coverDays).thenComparing(b -> b.zone().name()));

        double totalDemand = targets.stream().mapToDouble(z -> z.waterDemandMld() * days).sum();
        double totalUnmet = balances.stream().mapToDouble(ZoneBalance::unmetMl).sum();
        double demandMet = totalDemand == 0 ? 100 : 100 - totalUnmet / totalDemand * 100;
        long deficitZones = balances.stream().filter(b -> b.unmetMl() > 0).count();
        long tankerTrips = (long) Math.ceil(totalUnmet * TANKER_SHARE * 1000 / TANKER_KL);
        int teamsRequired = tankerTrips == 0 ? 0 : (int) Math.ceil(tankerTrips / (double) (days * TRIPS_PER_TEAM_PER_DAY));
        long expectedComplaints = Math.round(balances.stream().filter(b -> b.unmetMl() > 0)
                .mapToDouble(b -> b.zone().population() / 1000.0 * 0.5).sum());

        List<ResourceNeed> needs = List.of(need(s, ResourceType.UTILITY_TEAM, teamsRequired,
                "Tanker coordination: " + TRIPS_PER_TEAM_PER_DAY + " trips per team per day"));
        int deficit = totalDeficit(needs);

        double impact = round1(clamp((100 - demandMet) * 1.5 + Math.min(18, deficitZones * 2)
                + Math.min(20, deficit * 4) + (reduction >= 60 ? 10 : 0), 0, 100));

        List<AffectedZone> zones = new ArrayList<>();
        for (ZoneBalance b : balances) {
            String cover = Double.isInfinite(b.coverDays()) ? "unlimited" : String.format("%.1f days", b.coverDays());
            zones.add(new AffectedZone(b.zone().id(), b.zone().name(), level(b.coverDays(), days),
                    String.format("Reserve covers %s of the deficit; unmet demand %.1f ML.", cover, b.unmetMl())));
        }

        List<String> recs = new ArrayList<>();
        balances.stream().filter(b -> b.coverDays() < days).limit(3).forEach(b -> recs.add(String.format(
                "Start alternate-day supply in %s: stored water covers %.1f of the %d days.",
                b.zone().name(), b.coverDays(), days)));
        if (tankerTrips > 0) {
            recs.add(String.format("Plan about %,d tanker trips (%.0f kL each) for drinking water and critical facilities.", tankerTrips, TANKER_KL));
        }
        if (deficit > 0) {
            recs.add("Utility teams are short by " + deficit + " for tanker coordination; engage private tanker operators.");
        }
        balances.stream().filter(b -> b.unmetMl() > 0 && b.zone().criticalFacilities() > 0).findFirst()
                .ifPresent(b -> recs.add("Reserve supply for critical facilities first (" + b.zone().criticalFacilities()
                        + " in " + b.zone().name() + ")."));
        recs.add(deficitZones > 0
                ? "Issue a public water-conservation alert for affected zones with the supply schedule."
                : "Reserves cover the full period; publish a conservation advisory as a precaution.");

        List<SimulationResult.Metric> metrics = List.of(
                metric("Demand met over the period", 100, demandMet, "%", false),
                metric("Zones with unmet demand", 0, deficitZones, "zones", true),
                metric("Unmet demand", 0, totalUnmet, "ML", true),
                metric("Tanker trips needed", 0, tankerTrips, "trips", true),
                metric("Open complaints (city)", s.openComplaints(), s.openComplaints() + expectedComplaints,
                        "complaints", true));

        Map<String, Object> params = new LinkedHashMap<>();
        params.put("supplyReductionPct", reduction);
        params.put("durationDays", days);
        params.put("zone", zoneId == null ? "Citywide" : targets.get(0).name());
        if (zoneId != null) {
            params.put("zoneId", zoneId);
        }

        String target = zoneId == null ? "Citywide" : targets.get(0).name();
        String summary = String.format("A %d%% supply cut for %d days leaves %.1f ML unmet across %s; %.1f%% of "
                + "demand is still met.", reduction, days, totalUnmet, plural(deficitZones, "zone"), demandMet);

        return new SimulationResult(type(), title(), target, summary, impact, RiskLevel.fromScore(impact), metrics,
                zones, List.of(), needs, recs, List.of(
                "Daily deficit = normal demand (ML/day) x supply reduction.",
                "Stored water is used first; unmet demand = max(0, deficit x days - storage).",
                "Tankers cover drinking water and critical facilities (10% of unmet demand), " + (int) TANKER_KL
                        + " kL per trip; one utility team coordinates " + TRIPS_PER_TEAM_PER_DAY + " trips per day.",
                "Expected complaints = 0.5 per 1,000 residents in zones with unmet demand.",
                "Demand is assumed constant (no conservation response is modelled)."),
                params);
    }
}
