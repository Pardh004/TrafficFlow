package com.trafficflow.service;

/**
 * System operating modes for the traffic management service.
 */
public enum OperatingMode {

    /** The controller automatically selects phases and allocates green time from demand. */
    ADAPTIVE("Adaptive"),

    /** The controller follows a predefined cyclic timing plan. */
    FIXED_TIME("Fixed-Time"),

    /** An operator explicitly requests which corridor receives green priority. */
    MANUAL("Manual");

    private final String displayName;

    OperatingMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
