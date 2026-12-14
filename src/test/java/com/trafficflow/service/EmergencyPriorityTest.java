package com.trafficflow.service;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.controller.AdaptiveController;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.Vehicle;
import com.trafficflow.model.VehicleSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class EmergencyPriorityTest {

    private SignalTimingConfig timing;
    private TrafficManagementService service;
    private Intersection intersection;
    private int vehicleId = 1;

    @BeforeEach
    void setUp() {
        timing = SignalTimingConfig.defaults();
        service = new TrafficManagementService(
                new AdaptiveController(timing, 1.0, 0.5, 5.0), OperatingMode.ADAPTIVE, timing);
        intersection = new Intersection();
    }

    private Vehicle insertEmergency(Direction direction, double position, EmergencyVehicleType type) {
        Vehicle v = new Vehicle(vehicleId++, direction, 0.0, 10.0, type.getLengthMeters(), type);
        v.setPosition(position);
        intersection.getApproach(direction).insertVehicle(v);
        return v;
    }

    private void advance(double seconds, double step) {
        for (double t = 0; t < seconds - 1e-9; t += step) {
            service.update(step, intersection);
        }
    }

    private void assertNoConflictingGreens() {
        SignalColor north = service.getSignal(Direction.NORTH);
        SignalColor east = service.getSignal(Direction.EAST);
        boolean nsGo = north == SignalColor.GREEN || north == SignalColor.YELLOW;
        boolean ewGo = east == SignalColor.GREEN || east == SignalColor.YELLOW;
        assertFalse(nsGo && ewGo, "Emergency control must never create conflicting green phases");
    }

    @Test
    @DisplayName("An approaching emergency vehicle automatically receives priority")
    void emergencyVehicleReceivesPriority() {
        insertEmergency(Direction.EAST, 120.0, EmergencyVehicleType.AMBULANCE);

        service.update(0.1, intersection);
        assertTrue(service.isEmergencyActive(), "Emergency priority should activate automatically");
        assertEquals(Direction.EAST, service.getEmergencyStatus().direction());

        advance(6.0, 0.1);
        assertNoConflictingGreens();
        assertEquals(TrafficPhase.EW_GREEN, service.getCurrentPhase(),
                "The emergency approach's corridor must receive green");
        assertEquals(SignalColor.GREEN, service.getSignal(Direction.EAST));
        assertEquals(SignalColor.RED, service.getSignal(Direction.NORTH));
    }

    @Test
    @DisplayName("All four approaches are supported for emergency priority")
    void allFourApproachesSupported() {
        for (Direction direction : Direction.values()) {
            TrafficManagementService fresh = new TrafficManagementService(
                    new AdaptiveController(timing, 1.0, 0.5, 5.0), OperatingMode.ADAPTIVE, timing);
            Intersection freshIntersection = new Intersection();
            Vehicle v = new Vehicle(1, direction, 0.0, 10.0,
                    EmergencyVehicleType.FIRE_TRUCK.getLengthMeters(), EmergencyVehicleType.FIRE_TRUCK);
            v.setPosition(120.0);
            freshIntersection.getApproach(direction).insertVehicle(v);

            fresh.update(0.1, freshIntersection);
            assertTrue(fresh.isEmergencyActive(), "Emergency from " + direction + " must activate priority");
            assertEquals(direction, fresh.getEmergencyStatus().direction());

            for (int i = 0; i < 60; i++) {
                fresh.update(0.1, freshIntersection);
                SignalColor north = fresh.getSignal(Direction.NORTH);
                SignalColor east = fresh.getSignal(Direction.EAST);
                boolean nsGo = north == SignalColor.GREEN || north == SignalColor.YELLOW;
                boolean ewGo = east == SignalColor.GREEN || east == SignalColor.YELLOW;
                assertFalse(nsGo && ewGo);
            }

            TrafficPhase expected = (direction == Direction.NORTH || direction == Direction.SOUTH)
                    ? TrafficPhase.NS_GREEN : TrafficPhase.EW_GREEN;
            assertEquals(expected, fresh.getCurrentPhase(),
                    "Corridor serving " + direction + " must be green");
        }
    }

    @Test
    @DisplayName("Signal transition safety is maintained during emergency activation")
    void transitionSafetyMaintained() {
        insertEmergency(Direction.WEST, 100.0, EmergencyVehicleType.POLICE);
        for (int i = 0; i < 200; i++) {
            service.update(0.05, intersection);
            assertNoConflictingGreens();
        }
    }

    @Test
    @DisplayName("Multiple emergency requests: nearest is prioritised, then the next")
    void multipleEmergencyRequestsHandled() {
        Vehicle east = insertEmergency(Direction.EAST, 145.0, EmergencyVehicleType.AMBULANCE);
        insertEmergency(Direction.NORTH, 40.0, EmergencyVehicleType.FIRE_TRUCK);

        service.update(0.1, intersection);
        assertEquals(Direction.EAST, service.getEmergencyStatus().direction(),
                "The emergency vehicle nearest the stop line is prioritised first");

        // Simulate the East emergency vehicle crossing the stop line.
        east.setPassedStopLine(true);
        service.update(0.1, intersection);
        service.update(0.1, intersection);

        assertTrue(service.isEmergencyActive());
        assertEquals(Direction.NORTH, service.getEmergencyStatus().direction(),
                "Once the first emergency clears, the next one is served");
    }

    @Test
    @DisplayName("Emergency priority pre-empts manual requests")
    void emergencyPreemptsManual() {
        TrafficManagementService manual = new TrafficManagementService(
                new AdaptiveController(timing, 1.0, 0.5, 5.0), OperatingMode.MANUAL, timing);
        Intersection manualIntersection = new Intersection();

        assertTrue(manual.requestManualGreen(Direction.EAST, 20.0));
        manual.update(0.1, manualIntersection);
        assertTrue(manual.isGreenPriorityActive());

        Vehicle fireTruck = new Vehicle(1, Direction.NORTH, 0.0, 10.0,
                EmergencyVehicleType.FIRE_TRUCK.getLengthMeters(), EmergencyVehicleType.FIRE_TRUCK);
        fireTruck.setPosition(120.0);
        manualIntersection.getApproach(Direction.NORTH).insertVehicle(fireTruck);

        manual.update(0.1, manualIntersection);
        assertTrue(manual.isEmergencyActive(), "Emergency must pre-empt a manual request");
        assertEquals(Direction.NORTH, manual.getEmergencyStatus().direction());

        assertFalse(manual.requestManualGreen(Direction.SOUTH, 15.0),
                "Manual requests are rejected while emergency priority is active");
    }

    @Test
    @DisplayName("Operator can activate and cancel emergency priority")
    void operatorControl() {
        assertTrue(service.activateEmergencyPriority(Direction.WEST));
        assertTrue(service.isEmergencyActive());
        assertEquals(Direction.WEST, service.getEmergencyStatus().direction());

        advance(6.0, 0.1);
        assertEquals(TrafficPhase.EW_GREEN, service.getCurrentPhase());

        service.cancelEmergencyPriority();
        assertFalse(service.isEmergencyActive());
        assertTrue(service.isAutoAdvanceEnabled(), "Normal operation must resume after cancellation");
    }

    @Test
    @DisplayName("Emergency priority expires after its safety timeout when no vehicle clears")
    void emergencyPriorityExpires() {
        assertTrue(service.activateEmergencyPriority(Direction.SOUTH));
        advance(121.0, 1.0);
        assertFalse(service.isEmergencyActive(), "Emergency priority must not last indefinitely");
    }

    @Test
    @DisplayName("Normal adaptive operation resumes after the emergency vehicle clears")
    void adaptiveResumesAfterClearance() {
        Vehicle ambulance = insertEmergency(Direction.EAST, 140.0, EmergencyVehicleType.AMBULANCE);
        service.update(0.1, intersection);
        assertTrue(service.isEmergencyActive());

        ambulance.setPassedStopLine(true);
        service.update(0.1, intersection);
        service.update(0.1, intersection);
        assertFalse(service.isEmergencyActive(), "Clearing the emergency vehicle must end priority");
        assertTrue(service.isAutoAdvanceEnabled(), "Adaptive automatic operation must resume");
    }

    @Test
    @DisplayName("Emergency vehicles are visible in snapshots with a distinct type")
    void emergencyVehicleSnapshotType() {
        Vehicle ambulance = insertEmergency(Direction.NORTH, 90.0, EmergencyVehicleType.AMBULANCE);
        VehicleSnapshot snapshot = VehicleSnapshot.from(ambulance);

        assertTrue(snapshot.isEmergency());
        assertEquals(EmergencyVehicleType.AMBULANCE, snapshot.emergencyType());
    }

    @Test
    @DisplayName("Simulation engine can inject emergency vehicles from any approach")
    void engineSpawnsEmergencyVehicles() {
        SimulationConfig config = SimulationConfig.builder().duration(60.0).build();
        SimulationEngine engine = new SimulationEngine(
                config, new AdaptiveController(timing, 1.0, 0.5, 5.0));
        engine.start();

        for (Direction direction : Direction.values()) {
            Vehicle v = engine.spawnEmergencyVehicle(direction, EmergencyVehicleType.POLICE);
            assertNotNull(v, "Emergency vehicle should spawn on " + direction);
            assertTrue(v.isEmergency());
        }

        assertTrue(engine.getIntersection().getEmergencyVehicles().size() >= 1);
    }
}
