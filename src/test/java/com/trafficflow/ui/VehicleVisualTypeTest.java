package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.VehicleSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VehicleVisualTypeTest {

    private static VehicleSnapshot ordinary(int id, Direction direction) {
        return new VehicleSnapshot(id, direction, 0.0, 0.0, 4.5, 0.0, false, false);
    }

    private static VehicleSnapshot emergency(int id, EmergencyVehicleType type) {
        return new VehicleSnapshot(id, Direction.NORTH, 0.0, 0.0,
                type.getLengthMeters(), 0.0, false, false, type);
    }

    @Test
    @DisplayName("Emergency snapshots map to their exact emergency silhouette")
    void emergencyTypesMapExactly() {
        assertEquals(VehicleVisualType.AMBULANCE,
                VehicleVisualType.of(emergency(1, EmergencyVehicleType.AMBULANCE)));
        assertEquals(VehicleVisualType.FIRE_TRUCK,
                VehicleVisualType.of(emergency(2, EmergencyVehicleType.FIRE_TRUCK)));
        assertEquals(VehicleVisualType.POLICE,
                VehicleVisualType.of(emergency(3, EmergencyVehicleType.POLICE)));
    }

    @Test
    @DisplayName("Ordinary snapshots never map to an emergency silhouette")
    void ordinaryVehiclesNeverBecomeEmergency() {
        for (int id = 1; id <= 500; id++) {
            for (Direction direction : Direction.values()) {
                VehicleVisualType type = VehicleVisualType.of(ordinary(id, direction));
                assertFalse(type.isEmergency(), "Ordinary vehicle " + id + " mapped to " + type);
            }
        }
    }

    @Test
    @DisplayName("Ordinary traffic spans every normal silhouette category")
    void ordinaryTrafficCoversAllCategories() {
        Set<VehicleVisualType> seen = EnumSet.noneOf(VehicleVisualType.class);
        for (int id = 1; id <= 200; id++) {
            for (Direction direction : Direction.values()) {
                seen.add(VehicleVisualType.of(ordinary(id, direction)));
            }
        }
        assertTrue(seen.contains(VehicleVisualType.COMPACT));
        assertTrue(seen.contains(VehicleVisualType.SEDAN));
        assertTrue(seen.contains(VehicleVisualType.SUV));
        assertTrue(seen.contains(VehicleVisualType.BUS));
        assertTrue(seen.contains(VehicleVisualType.TRUCK));
    }

    @Test
    @DisplayName("A vehicle keeps the same visual category across frames")
    void categoryIsStable() {
        VehicleSnapshot vehicle = ordinary(42, Direction.SOUTH);
        VehicleVisualType first = VehicleVisualType.of(vehicle);
        for (int frame = 0; frame < 20; frame++) {
            assertEquals(first, VehicleVisualType.of(vehicle));
        }
    }
}
