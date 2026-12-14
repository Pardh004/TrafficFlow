package com.trafficflow.model;

/**
 * Immutable description of the current emergency-priority state.
 *
 * @param active          whether emergency priority is currently in effect
 * @param direction       the approach direction being prioritised (null when inactive)
 * @param vehicleType     the emergency vehicle type that triggered priority (null when inactive)
 * @param startedAt       simulation time when priority began
 * @param elapsedSeconds  seconds elapsed since priority began
 * @param message         human-readable status message
 */
public record EmergencyStatus(
        boolean active,
        Direction direction,
        EmergencyVehicleType vehicleType,
        double startedAt,
        double elapsedSeconds,
        String message
) {
    public EmergencyStatus {
        startedAt = Math.max(0.0, startedAt);
        elapsedSeconds = Math.max(0.0, elapsedSeconds);
        message = (message == null) ? "" : message;
    }

    public static EmergencyStatus inactive() {
        return new EmergencyStatus(false, null, null, 0.0, 0.0, "No emergency priority");
    }

    public static EmergencyStatus active(Direction direction,
                                         EmergencyVehicleType vehicleType,
                                         double startedAt,
                                         double elapsedSeconds) {
        String type = (vehicleType == null) ? "Emergency vehicle" : vehicleType.getDisplayName();
        return new EmergencyStatus(true, direction, vehicleType, startedAt, elapsedSeconds,
                "EMERGENCY PRIORITY ACTIVE: " + direction);
    }

    public String label() {
        if (!active) {
            return message;
        }
        return "EMERGENCY PRIORITY ACTIVE: " + direction;
    }
}
