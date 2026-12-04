package com.urbansync.model;

/**
 * Incident severity. {@code rank} orders severities for prioritisation;
 * {@code healthWeight} is how much one active incident of this severity
 * weighs in the City Health Score.
 */
public enum Severity {
    LOW(1, 1),
    MEDIUM(2, 2),
    HIGH(3, 5),
    CRITICAL(4, 10);

    private final int rank;
    private final int healthWeight;

    Severity(int rank, int healthWeight) {
        this.rank = rank;
        this.healthWeight = healthWeight;
    }

    public int rank() {
        return rank;
    }

    public int healthWeight() {
        return healthWeight;
    }
}
