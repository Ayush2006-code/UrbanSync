package com.urbansync.simulation;

import com.urbansync.model.ResourceType;
import com.urbansync.model.ScenarioType;
import com.urbansync.model.TrafficLevel;
import com.urbansync.util.JsonSerializable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The explainable outcome of one simulation: before/after metrics, affected zones and
 * roads, resource needs, recommendations and the assumptions behind the estimate.
 * All values are rule-based estimates, not predictions.
 */
public record SimulationResult(ScenarioType scenario, String title, String targetName, String summary,
                               double impactScore, RiskLevel riskLevel, List<Metric> metrics,
                               List<AffectedZone> affectedZones, List<RoadImpact> roadImpacts,
                               List<ResourceNeed> resourceNeeds, List<String> recommendations,
                               List<String> assumptions, Map<String, Object> parameters)
        implements JsonSerializable {

    public static final String DISCLAIMER = "Hypothetical estimate based on documented rules and the current "
            + "recorded city state. It is not a forecast and no operational records were changed.";

    public SimulationResult {
        metrics = List.copyOf(metrics);
        affectedZones = List.copyOf(affectedZones);
        roadImpacts = List.copyOf(roadImpacts);
        resourceNeeds = List.copyOf(resourceNeeds);
        recommendations = List.copyOf(recommendations);
        assumptions = List.copyOf(assumptions);
        parameters = Map.copyOf(parameters);
    }

    /** A before/after comparison. {@code higherIsWorse} tells the UI how to colour the change. */
    public record Metric(String label, double before, double after, String unit, boolean higherIsWorse) {
    }

    public record AffectedZone(long zoneId, String zoneName, RiskLevel level, String detail) {
    }

    public record RoadImpact(long roadId, String roadName, double beforeRatio, double afterRatio,
                             TrafficLevel before, TrafficLevel after) {
    }

    public record ResourceNeed(ResourceType type, String label, int required, int available, int deficit,
                               String note) {
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("scenario", scenario);
        json.put("title", title);
        json.put("targetName", targetName);
        json.put("summary", summary);
        json.put("impactScore", impactScore);
        json.put("riskLevel", riskLevel);
        json.put("metrics", metrics);
        json.put("affectedZones", affectedZones);
        json.put("roadImpacts", roadImpacts);
        json.put("resourceNeeds", resourceNeeds);
        json.put("recommendations", recommendations);
        json.put("assumptions", assumptions);
        json.put("parameters", new LinkedHashMap<>(parameters));
        json.put("disclaimer", DISCLAIMER);
        return json;
    }
}
