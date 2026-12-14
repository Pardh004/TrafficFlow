package com.trafficflow.model;

/**
 * Supported emergency vehicle types. Each type carries a display name and a
 * distinct colour palette used by the visualisation layer to make emergency
 * vehicles immediately recognisable.
 */
public enum EmergencyVehicleType {

    AMBULANCE("Ambulance", "#f5f7fa", "#ff3b30", 5.6),
    FIRE_TRUCK("Fire Truck", "#d92b2b", "#ffd60a", 8.5),
    POLICE("Police Vehicle", "#2f6bff", "#f5f7fa", 5.0);

    private final String displayName;
    private final String bodyColor;
    private final String accentColor;
    private final double lengthMeters;

    EmergencyVehicleType(String displayName, String bodyColor, String accentColor, double lengthMeters) {
        this.displayName = displayName;
        this.bodyColor = bodyColor;
        this.accentColor = accentColor;
        this.lengthMeters = lengthMeters;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBodyColor() {
        return bodyColor;
    }

    public String getAccentColor() {
        return accentColor;
    }

    public double getLengthMeters() {
        return lengthMeters;
    }
}
