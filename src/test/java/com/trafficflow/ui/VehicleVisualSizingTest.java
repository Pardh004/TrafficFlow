package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.VehicleSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleVisualSizingTest {

    private static final double EPS = 1e-6;

    private static VehicleSnapshot ordinary(double lengthMeters) {
        return new VehicleSnapshot(1, Direction.NORTH, 0.0, 0.0,
                lengthMeters, 0.0, false, false);
    }

    private static VehicleSnapshot emergency(EmergencyVehicleType type) {
        return new VehicleSnapshot(2, Direction.NORTH, 0.0, 0.0,
                type.getLengthMeters(), 0.0, false, false, type);
    }

    private static double safeSpacing(double vehicleLengthMeters, double ppm) {
        return (vehicleLengthMeters / 2.0
                + VehicleVisualSizing.DESIRED_GAP_METERS
                + VehicleVisualSizing.MIN_FOLLOWER_LENGTH_METERS / 2.0)
                * ppm * VehicleVisualSizing.SAFETY_RATIO;
    }

    /** Matches the default intersection viewport used by the application. */
    private static double defaultUniformPpm() {
        return IntersectionGeometry.of(979, 760).uniformMetersToPixels();
    }

    @Test
    @DisplayName("Normal vehicles are about 30-40% larger than the original floor")
    void normalVehicleIsThirtyToFortyPercentLarger() {
        VehicleVisualSizing.Size size = VehicleVisualSizing.compute(
                ordinary(4.5), defaultUniformPpm());

        double increase = size.length() / VehicleVisualSizing.BASE_VISUAL_LENGTH;
        assertTrue(increase >= 1.30 && increase <= 1.40,
                "Expected a 30-40% length increase, got " + increase);
        assertEquals(size.length() * VehicleVisualSizing.WIDTH_RATIO,
                size.width(), EPS);
    }

    @Test
    @DisplayName("Queued vehicles keep a visible pixel gap in every direction")
    void queuedVehiclesKeepVisibleGap() {
        double ppm = defaultUniformPpm();
        VehicleVisualSizing.Size normal = VehicleVisualSizing.compute(ordinary(4.5), ppm);

        double normalCentreDistance = 12.5 * ppm;
        assertTrue(normalCentreDistance - normal.length() >= 2.0,
                "Normal queue gap is too small: " + (normalCentreDistance - normal.length()));

        for (EmergencyVehicleType type : EmergencyVehicleType.values()) {
            VehicleVisualSizing.Size emergency = VehicleVisualSizing.compute(
                    emergency(type), ppm);
            double centreDistance = (type.getLengthMeters() / 2.0
                    + VehicleVisualSizing.DESIRED_GAP_METERS
                    + 4.5 / 2.0) * ppm;
            double visualGap = centreDistance - (emergency.length() + normal.length()) / 2.0;
            assertTrue(visualGap >= 2.0,
                    type + " queue gap is too small: " + visualGap);
        }
    }

    @Test
    @DisplayName("Queued silhouettes never exceed their safe centre spacing")
    void silhouettesNeverOverlap() {
        for (double ppm = 0.10; ppm <= 6.0; ppm += 0.05) {
            VehicleVisualSizing.Size normal = VehicleVisualSizing.compute(ordinary(4.5), ppm);
            assertTrue(normal.length() <= safeSpacing(4.5, ppm) + EPS,
                    "Normal vehicle overlaps at ppm " + ppm);

            for (EmergencyVehicleType type : EmergencyVehicleType.values()) {
                VehicleVisualSizing.Size emergency = VehicleVisualSizing.compute(
                        emergency(type), ppm);
                assertTrue(emergency.length() <= safeSpacing(type.getLengthMeters(), ppm) + EPS,
                        type + " overlaps at ppm " + ppm);
            }
        }
    }

    @Test
    @DisplayName("Emergency silhouettes stay at least as large as ordinary traffic")
    void emergencyVehiclesRemainDistinctInScale() {
        double ppm = defaultUniformPpm();
        double normalLength = VehicleVisualSizing.compute(ordinary(4.5), ppm).length();

        for (EmergencyVehicleType type : EmergencyVehicleType.values()) {
            double emergencyLength = VehicleVisualSizing.compute(emergency(type), ppm).length();
            assertTrue(emergencyLength >= normalLength - EPS,
                    type + " should not be smaller than an ordinary car");
        }
    }

    @Test
    @DisplayName("Large windows hit the visual caps instead of growing without bound")
    void largeWindowsUseCaps() {
        VehicleVisualSizing.Size normal = VehicleVisualSizing.compute(ordinary(4.5), 10.0);
        VehicleVisualSizing.Size fireTruck = VehicleVisualSizing.compute(
                emergency(EmergencyVehicleType.FIRE_TRUCK), 10.0);

        assertEquals(VehicleVisualSizing.MAX_NORMAL_LENGTH, normal.length(), EPS);
        assertEquals(VehicleVisualSizing.MAX_EMERGENCY_LENGTH, fireTruck.length(), EPS);
    }

    @Test
    @DisplayName("Tiny available spacing falls back to the safe cap")
    void tinySpacingFallsBackToSafeCap() {
        double ppm = 0.1;
        VehicleVisualSizing.Size size = VehicleVisualSizing.compute(ordinary(4.5), ppm);
        assertEquals(safeSpacing(4.5, ppm), size.length(), EPS);
        assertTrue(size.length() > 0.0);
    }

    @Test
    @DisplayName("Emergency silhouettes use slightly chunkier proportions")
    void emergencyProportionsAreChunkier() {
        double ppm = 2.0;
        VehicleVisualSizing.Size ambulance = VehicleVisualSizing.compute(
                emergency(EmergencyVehicleType.AMBULANCE), ppm);
        assertEquals(ambulance.length() * VehicleVisualSizing.EMERGENCY_WIDTH_RATIO,
                ambulance.width(), EPS);
    }
}
