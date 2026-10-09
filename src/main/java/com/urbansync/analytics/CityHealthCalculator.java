package com.urbansync.analytics;

import com.urbansync.util.JsonSerializable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes the explainable City Health Score (0-100) for the whole city or one zone.
 *
 * <pre>
 * Component (weight)        Score formula
 * Incident pressure (35%)   100 - min(100, 6 x weighted active incidents per 100,000 residents)
 *                           weights: CRITICAL 10, HIGH 5, MEDIUM 2, LOW 1
 * Traffic flow (25%)        100 - 100 x clamp((avg congestion ratio - 0.40) / 0.60) - min(20, 5 x closed roads)
 * Resource readiness (25%)  100 x available resources / all resources
 * Complaint backlog (15%)   100 - min(60, 15 x open complaints per 10,000 residents)
 *                               - 40 x (overdue open complaints / open complaints)
 * Overall                   weighted sum, rounded; grade Healthy &ge; 80, Stable &ge; 60, Strained &ge; 40, else Critical
 * </pre>
 *
 * <p>The calculator is a pure function of its inputs, which makes it easy to test and to explain.</p>
 */
public final class CityHealthCalculator {

    public static final double W_INCIDENTS = 0.35;
    public static final double W_TRAFFIC = 0.25;
    public static final double W_RESOURCES = 0.25;
    public static final double W_COMPLAINTS = 0.15;

    private CityHealthCalculator() {
    }

    /** Inputs for one area (city or zone). {@code avgCongestionRatio} is null when the area has no open roads. */
    public record HealthInputs(long population, int weightedActiveIncidents, Double avgCongestionRatio,
                               int closedRoads, int availableResources, int totalResources,
                               long openComplaints, long overdueComplaints) {
    }

    public record Component(String key, String label, int score, double weight, String explanation) {
    }

    public record HealthScore(int score, String grade, List<Component> components) implements JsonSerializable {
        @Override
        public Map<String, Object> toJson() {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("score", score);
            json.put("grade", grade);
            json.put("components", components);
            return json;
        }
    }

    public static HealthScore calculate(HealthInputs in) {
        double per100k = in.population() <= 0 ? in.weightedActiveIncidents()
                : in.weightedActiveIncidents() / (in.population() / 100_000.0);
        int incidentScore = clampScore(100 - Math.min(100, per100k * 6));

        int trafficScore;
        String trafficExplanation;
        if (in.avgCongestionRatio() == null) {
            trafficScore = clampScore(100 - Math.min(20, in.closedRoads() * 5));
            trafficExplanation = "No open roads measured; " + in.closedRoads() + " closed";
        } else {
            double congestion = clamp01((in.avgCongestionRatio() - 0.40) / 0.60) * 100;
            trafficScore = clampScore(100 - congestion - Math.min(20, in.closedRoads() * 5));
            trafficExplanation = String.format("Average congestion %.0f%% of capacity; %d road(s) closed",
                    in.avgCongestionRatio() * 100, in.closedRoads());
        }

        int resourceScore = in.totalResources() == 0 ? 0
                : clampScore(100.0 * in.availableResources() / in.totalResources());

        double per10k = in.population() <= 0 ? in.openComplaints() : in.openComplaints() / (in.population() / 10_000.0);
        double overdueShare = in.openComplaints() == 0 ? 0 : (double) in.overdueComplaints() / in.openComplaints();
        int complaintScore = clampScore(100 - Math.min(60, per10k * 15) - overdueShare * 40);

        List<Component> components = List.of(
                new Component("incidents", "Incident pressure", incidentScore, W_INCIDENTS,
                        String.format("Weighted active incidents %d (%.1f per 100k residents)",
                                in.weightedActiveIncidents(), per100k)),
                new Component("traffic", "Traffic flow", trafficScore, W_TRAFFIC, trafficExplanation),
                new Component("resources", "Resource readiness", resourceScore, W_RESOURCES,
                        String.format("%d of %d resources available", in.availableResources(), in.totalResources())),
                new Component("complaints", "Complaint backlog", complaintScore, W_COMPLAINTS,
                        String.format("%d open complaint(s), %d overdue", in.openComplaints(), in.overdueComplaints())));

        double total = components.stream().mapToDouble(c -> c.score() * c.weight()).sum();
        int score = clampScore(total);
        return new HealthScore(score, grade(score), components);
    }

    public static String grade(int score) {
        if (score >= 80) {
            return "Healthy";
        }
        if (score >= 60) {
            return "Stable";
        }
        if (score >= 40) {
            return "Strained";
        }
        return "Critical";
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static int clampScore(double v) {
        return (int) Math.round(Math.max(0, Math.min(100, v)));
    }
}
