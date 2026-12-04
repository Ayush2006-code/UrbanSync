package com.urbansync.simulation;

/** Banding of a 0-100 impact score. */
public enum RiskLevel {
    LOW, MODERATE, HIGH, SEVERE;

    public static RiskLevel fromScore(double score) {
        if (score >= 75) {
            return SEVERE;
        }
        if (score >= 50) {
            return HIGH;
        }
        if (score >= 25) {
            return MODERATE;
        }
        return LOW;
    }
}
