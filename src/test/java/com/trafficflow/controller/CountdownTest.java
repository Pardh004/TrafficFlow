package com.trafficflow.controller;

import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.DemandLevel;
import com.trafficflow.model.Direction;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.SignalStatus;
import com.trafficflow.model.SimulationSnapshot;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.model.Vehicle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies synchronized signal countdowns and waiting-time prediction.
 */
public class CountdownTest {

    @Test
    @DisplayName("Fixed-time green countdown decreases with simulation time")
    void fixedTimeGreenCountdown() {
        FixedTimeController controller = new FixedTimeController(30.0, 20.0, 4.0, 2.0);
        var intersection = new com.trafficflow.model.Intersection();

        assertEquals(30.0, controller.getRemainingGreenTime(), 1e-9);
        controller.update(5.0, intersection);
        assertEquals(25.0, controller.getRemainingGreenTime(), 1e-9);
        controller.update(10.0, intersection);
        assertEquals(15.0, controller.getRemainingGreenTime(), 1e-9);
    }

    @Test
    @DisplayName("Fixed-time expected green is the active green remainder plus clearance")
    void fixedTimeExpectedGreenDuringGreen() {
        FixedTimeController controller = new FixedTimeController(30.0, 20.0, 4.0, 2.0);
        var intersection = new com.trafficflow.model.Intersection();

        controller.update(5.0, intersection);
        // NS active: 25s green left + 4s yellow + 2s all-red
        assertEquals(31.0, controller.getExpectedGreenIn(Direction.EAST), 1e-9);
        assertEquals(31.0, controller.getExpectedGreenIn(Direction.WEST), 1e-9);
        assertEquals(0.0, controller.getExpectedGreenIn(Direction.NORTH), 1e-9);
    }

    @Test
    @DisplayName("Fixed-time yellow and all-red countdowns are accurate")
    void fixedTimeYellowAndAllRedCountdown() {
        FixedTimeController controller = new FixedTimeController(30.0, 20.0, 4.0, 2.0);
        var intersection = new com.trafficflow.model.Intersection();

        controller.update(30.0, intersection);
        assertEquals(TrafficPhase.NS_YELLOW, controller.getCurrentPhase());
        assertEquals(4.0, controller.getRemainingYellowTime(), 1e-9);
        assertEquals(0.0, controller.getRemainingGreenTime(), 1e-9);
        // EW green arrives after the 4s yellow + 2s all-red
        assertEquals(6.0, controller.getExpectedGreenIn(Direction.EAST), 1e-9);

        controller.update(2.0, intersection);
        assertEquals(2.0, controller.getRemainingYellowTime(), 1e-9);
        assertEquals(4.0, controller.getExpectedGreenIn(Direction.EAST), 1e-9);

        controller.update(2.0, intersection);
        assertEquals(TrafficPhase.ALL_RED, controller.getCurrentPhase());
        assertEquals(0.0, controller.getRemainingYellowTime(), 1e-9);
        assertEquals(2.0, controller.getExpectedGreenIn(Direction.EAST), 1e-9);

        controller.update(2.0, intersection);
        assertEquals(TrafficPhase.EW_GREEN, controller.getCurrentPhase());
        assertEquals(20.0, controller.getRemainingGreenTime(), 1e-9);
        assertEquals(0.0, controller.getExpectedGreenIn(Direction.EAST), 1e-9);
        assertEquals(26.0, controller.getExpectedGreenIn(Direction.NORTH), 1e-9);
    }

    @Test
    @DisplayName("Adaptive green countdown decreases synchronously while holding green")
    void adaptiveGreenCountdownDecreases() {
        AdaptiveController controller = new AdaptiveController(SignalTimingConfig.defaults(), 1.0, 0.5, 5.0);
        var intersection = new com.trafficflow.model.Intersection();

        // Dominant NS demand with a small EW trickle so the controller holds green.
        for (int i = 0; i < 8; i++) {
            Vehicle v = new Vehicle(i + 1, Direction.NORTH, 0.0, 0.0, 4.5);
            v.setPosition(150.0 - i * 8.0);
            v.step(4.0);
            intersection.getApproach(Direction.NORTH).insertVehicle(v);
        }
        Vehicle opposing = new Vehicle(50, Direction.EAST, 0.0, 0.0, 4.5);
        opposing.setPosition(140.0);
        intersection.getApproach(Direction.EAST).insertVehicle(opposing);

        double previous = Double.MAX_VALUE;
        for (int i = 0; i < 10; i++) {
            controller.update(0.5, intersection);
            assertEquals(TrafficPhase.NS_GREEN, controller.getCurrentPhase());
            double remaining = controller.getRemainingGreenTime();
            assertTrue(remaining > 0.0, "Green should have remaining time while holding");
            assertTrue(remaining < previous, "Green countdown must decrease each tick");
            previous = remaining;
        }
    }

    @Test
    @DisplayName("Engine TrafficSnapshot exposes synchronized per-direction signal statuses")
    void engineSnapshotExposesSignalStatuses() {
        SimulationConfig config = ScenarioPreset.BALANCED_TRAFFIC.toConfig(7L);
        AdaptiveController controller = new AdaptiveController(SignalTimingConfig.defaults(), 1.0, 0.5, 5.0);
        SimulationEngine engine = new SimulationEngine(config, controller);
        engine.start();

        for (int i = 0; i < 20; i++) {
            engine.step();
        }

        TrafficSnapshot snapshot = engine.createTrafficSnapshot("ADAPTIVE");
        assertEquals("ADAPTIVE", snapshot.operatingMode());

        for (Direction dir : Direction.values()) {
            SignalStatus status = snapshot.signalStatus(dir);
            assertNotNull(status, "Every direction must have a signal status");
            assertEquals(dir, status.direction());
            assertEquals(engine.getIntersection().getSignal(dir), status.color());
            assertEquals(engine.getIntersection().getQueueLength(dir), status.queueLength());
            assertEquals(engine.getIntersection().getApproachingVehicleCount(dir), status.approachingVehicles());
            assertNotNull(status.demandLevel());

            if (status.color() == SignalColor.GREEN) {
                assertEquals(engine.getController().getRemainingGreenTime(), status.remainingGreenSeconds(), 1e-9);
                assertEquals(0.0, status.expectedGreenInSeconds(), 1e-9);
            } else if (status.color() == SignalColor.YELLOW) {
                assertEquals(engine.getController().getRemainingYellowTime(), status.remainingYellowSeconds(), 1e-9);
            } else {
                assertEquals(0.0, status.remainingGreenSeconds(), 1e-9);
            }
        }
    }

    @Test
    @DisplayName("Signal status demand classification matches live queue and approaching counts")
    void signalStatusDemandClassification() {
        SignalStatus idle = new SignalStatus(Direction.NORTH, TrafficPhase.NS_GREEN, SignalColor.GREEN,
                20, 0, 0, false, 0, 0, 0, 0, DemandLevel.LOW);
        assertEquals(DemandLevel.LOW, idle.demandLevel());

        SignalStatus heavy = new SignalStatus(Direction.NORTH, TrafficPhase.NS_GREEN, SignalColor.GREEN,
                20, 0, 0, false, 12, 6, 30, 45,
                DemandLevel.classify(12, 6, 45));
        assertEquals(DemandLevel.VERY_HIGH, heavy.demandLevel());
    }

    @Test
    @DisplayName("SignalStatus sanitizes negative inputs")
    void signalStatusSanitizesInputs() {
        SignalStatus status = new SignalStatus(Direction.WEST, TrafficPhase.EW_GREEN, SignalColor.GREEN,
                -5, -1, -3, false, -2, -4, -10, -20, DemandLevel.LOW);
        assertEquals(0.0, status.remainingGreenSeconds(), 1e-9);
        assertEquals(0.0, status.remainingYellowSeconds(), 1e-9);
        assertEquals(0.0, status.expectedGreenInSeconds(), 1e-9);
        assertEquals(0, status.queueLength());
        assertEquals(0, status.approachingVehicles());
    }

    @Test
    @DisplayName("TrafficSnapshot is immutable and defensive")
    void trafficSnapshotImmutability() {
        SimulationSnapshot base = new SimulationEngine(
                ScenarioPreset.BALANCED_TRAFFIC.toConfig(1L),
                new FixedTimeController()).createSnapshot();
        TrafficSnapshot snapshot = TrafficSnapshot.builder(base).operatingMode("FIXED").build();

        assertThrows(UnsupportedOperationException.class, () ->
                snapshot.signalStatuses().clear());
        assertEquals("FIXED", snapshot.operatingMode());
        assertEquals(base.simulationTime(), snapshot.simulationTime(), 1e-9);
    }
}
