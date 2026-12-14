package com.trafficflow.app;

import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.service.OperatingMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for the application controller that backs the UI. These run
 * headless and exercise the same command paths the JavaFX controls invoke.
 */
public class TrafficSystemControllerTest {

    private SimulationConfig template;
    private TrafficScenario scenario;
    private TrafficSystemController controller;

    @BeforeEach
    void setUp() {
        template = ScenarioPreset.NORMAL_TRAFFIC.toConfig(5L);
        scenario = TrafficScenario.fromPreset(ScenarioPreset.NORMAL_TRAFFIC);
        controller = new TrafficSystemController(template, scenario);
    }

    private void run(double seconds, double realStep) {
        for (double t = 0; t < seconds - 1e-9; t += realStep) {
            controller.update(realStep);
        }
    }

    @Test
    @DisplayName("Snapshot carries mode, signal statuses and analytics")
    void snapshotCarriesFullState() {
        TrafficSnapshot snapshot = controller.createSnapshot();

        assertEquals(controller.getOperatingMode().name(), snapshot.operatingMode());
        assertEquals(4, snapshot.signalStatuses().size());
        assertNotNull(snapshot.analytics());
        assertNotNull(snapshot.emergencyStatus());
        assertFalse(snapshot.emergencyStatus().active());
    }

    @Test
    @DisplayName("Fixed-time mode rebuilds with the fixed controller and runs")
    void fixedTimeModeRuns() {
        controller.setOperatingMode(OperatingMode.FIXED_TIME);

        assertEquals(TrafficSystemController.ControllerAlgorithm.FIXED_TIME,
                controller.getControllerAlgorithm());
        assertEquals(OperatingMode.FIXED_TIME, controller.getOperatingMode());

        controller.start();
        run(2.0, 0.1);
        assertTrue(controller.getSimulationTime() > 0.0);
    }

    @Test
    @DisplayName("Manual mode holds the phase and honours a manual green request")
    void manualModeHonoursRequest() {
        controller.start();
        controller.setOperatingMode(OperatingMode.MANUAL);
        assertEquals(OperatingMode.MANUAL, controller.getOperatingMode());

        run(5.0, 0.1);
        assertEquals(SignalColor.RED, controller.createSnapshot().signalStatuses().get(Direction.EAST).color());

        assertTrue(controller.requestManualGreen(Direction.EAST, 20.0));
        run(12.0, 0.1);

        TrafficSnapshot snapshot = controller.createSnapshot();
        assertEquals(SignalColor.GREEN, snapshot.signalStatuses().get(Direction.EAST).color());
        assertFalse(controller.getManualHistory().isEmpty());
    }

    @Test
    @DisplayName("Returning to adaptive mode resumes automatic operation")
    void returnToAdaptive() {
        controller.start();
        controller.setOperatingMode(OperatingMode.MANUAL);
        run(2.0, 0.1);

        controller.setOperatingMode(OperatingMode.ADAPTIVE);
        assertEquals(OperatingMode.ADAPTIVE, controller.getOperatingMode());
        assertEquals(TrafficSystemController.ControllerAlgorithm.ADAPTIVE,
                controller.getControllerAlgorithm());
    }

    @Test
    @DisplayName("Emergency vehicle detection is visible through the controller snapshot")
    void emergencyVisibleThroughSnapshot() {
        controller.start();
        controller.getEngine().spawnEmergencyVehicle(Direction.WEST, EmergencyVehicleType.POLICE);
        controller.update(0.1);

        TrafficSnapshot snapshot = controller.createSnapshot();
        assertTrue(snapshot.emergencyStatus().active());
        assertEquals(Direction.WEST, snapshot.emergencyStatus().direction());
    }

    @Test
    @DisplayName("Changing scenario mid-simulation preserves vehicles and updates rates")
    void scenarioChangePreservesVehicles() {
        controller.start();
        run(30.0, 0.1);
        int activeBefore = controller.getEngine().getIntersection().getTotalActiveVehicles();
        assertTrue(activeBefore > 0);

        controller.setScenario(TrafficScenario.fromPreset(ScenarioPreset.RUSH_HOUR));

        assertEquals(activeBefore, controller.getEngine().getIntersection().getTotalActiveVehicles());
        assertEquals(36.0, controller.getEngine().getSpawner().getArrivalRate(Direction.NORTH), 1e-9);
        assertEquals(ScenarioPreset.RUSH_HOUR.name(), controller.getScenario().id());
    }

    @Test
    @DisplayName("Reset returns the simulation to the ready state and re-applies the scenario")
    void resetReturnsToReady() {
        controller.start();
        run(10.0, 0.1);
        assertTrue(controller.getSimulationTime() > 0.0);

        controller.reset();
        assertEquals(0.0, controller.getSimulationTime(), 1e-9);
        assertFalse(controller.isRunning());
        assertEquals(0, controller.getEngine().getIntersection().getTotalActiveVehicles());
        assertEquals(12.0, controller.getEngine().getSpawner().getArrivalRate(Direction.NORTH), 1e-9);
    }

    @Test
    @DisplayName("Speed multiplier is applied to the engine")
    void speedMultiplierApplied() {
        controller.start();
        controller.setSpeedMultiplier(2.0);
        assertEquals(2.0, controller.getSpeedMultiplier(), 1e-9);

        controller.update(1.0);
        assertEquals(2.0, controller.getSimulationTime(), 1e-6);
    }
}
