package com.trafficflow.model;

/**
 * Coarse classification of the traffic demand observed on a single approach.
 * Used by the analytics layer and dashboards to present demand consistently
 * without recomputing thresholds in the UI.
 */
public enum DemandLevel {

    LOW("Low"),
    MODERATE("Moderate"),
    HIGH("High"),
    VERY_HIGH("Very High");

    private final String displayName;

    DemandLevel(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Classifies the demand for an approach.
     *
     * @param queueLength         number of stopped vehicles waiting at/upstream of the stop line
     * @param approachingVehicles number of moving vehicles still approaching the stop line
     * @param maxWaitSeconds      longest waiting time among queued vehicles
     * @return demand level
     */
    public static DemandLevel classify(int queueLength, int approachingVehicles, double maxWaitSeconds) {
        int queue = Math.max(0, queueLength);
        int approaching = Math.max(0, approachingVehicles);
        double wait = Math.max(0.0, maxWaitSeconds);

        // Weighted load: queued cars dominate, approaching cars contribute partially,
        // and sustained waiting raises the perceived demand.
        double load = queue + 0.5 * approaching + wait / 20.0;

        if (load < 2.5) {
            return LOW;
        }
        if (load < 6.0) {
            return MODERATE;
        }
        if (load < 12.0) {
            return HIGH;
        }
        return VERY_HIGH;
    }
}
