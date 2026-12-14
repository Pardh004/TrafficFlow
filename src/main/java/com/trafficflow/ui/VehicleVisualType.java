package com.trafficflow.ui;

import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.VehicleSnapshot;

/**
 * Presentation-only vehicle categories. Normal vehicles do not carry a body
 * style in the simulation model, so a stable hash of the vehicle id selects a
 * category. The choice never affects position, length, spacing or collision
 * geometry; it only affects the silhouette drawn on the canvas.
 */
enum VehicleVisualType {

    COMPACT,
    SEDAN,
    SUV,
    BUS,
    TRUCK,
    AMBULANCE,
    FIRE_TRUCK,
    POLICE;

    static VehicleVisualType of(VehicleSnapshot vehicle) {
        EmergencyVehicleType emergencyType = vehicle.emergencyType();
        if (emergencyType != null) {
            return switch (emergencyType) {
                case AMBULANCE -> AMBULANCE;
                case FIRE_TRUCK -> FIRE_TRUCK;
                case POLICE -> POLICE;
            };
        }

        int bucket = Math.floorMod(
                vehicle.id() * 31 + vehicle.origin().ordinal() * 17, 100);
        if (bucket < 26) {
            return SEDAN;
        }
        if (bucket < 52) {
            return COMPACT;
        }
        if (bucket < 72) {
            return SUV;
        }
        if (bucket < 86) {
            return BUS;
        }
        return TRUCK;
    }

    boolean isEmergency() {
        return this == AMBULANCE || this == FIRE_TRUCK || this == POLICE;
    }
}
