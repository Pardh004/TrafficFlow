package com.trafficflow.config;

import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;

import java.util.Objects;

/**
 * A scheduled emergency-vehicle injection used by the emergency scenario.
 *
 * @param triggerTimeSeconds simulation time at which the vehicle is injected
 * @param direction          approach the vehicle enters from
 * @param vehicleType        emergency vehicle type
 */
public record EmergencyEvent(double triggerTimeSeconds, Direction direction, EmergencyVehicleType vehicleType) {

    public EmergencyEvent {
        if (!Double.isFinite(triggerTimeSeconds) || triggerTimeSeconds < 0.0) {
            throw new IllegalArgumentException("Trigger time must be non-negative and finite");
        }
        Objects.requireNonNull(direction, "Direction cannot be null");
        Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
    }
}
