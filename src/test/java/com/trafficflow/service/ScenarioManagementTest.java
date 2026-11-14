package com.trafficflow.service;

import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.SimulationSnapshot;
import com.trafficflow.model.Vehicle;
import com.trafficflow.model.VehicleSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ScenarioManagementTest {

    @Test
    @DisplayName("All seven required scenarios are available")
    void requiredScenariosExist() {
        assertNotNull(ScenarioPreset.NORMAL_TRAFFIC);
        assertNotNull(ScenarioPreset.RUSH_HOUR);
        assertNotNull(ScenarioPreset.NORTH_SOUTH_HEAVY);
        assertNotNull(ScenarioPreset.EAST_WEST_HEAVY);
        assertNotNull(ScenarioPreset.UNEVEN_TRAFFIC_DISTRIBUTION);
        assertNotNull(ScenarioPreset.EMERGENCY_VEHICLE);
        assertNotNull(ScenarioPreset.CUSTOM);
    }

    @Test
    @DisplayName("Normal traffic is balanced across all four approaches")
    void normalTrafficDistribution() {
        Map<Direction, Double> rates = ScenarioPreset.NORMAL_TRAFFIC.getArrivalRates();
        for (Direction dir : Direction.values()) {
            assertEquals(12.0, rates.get(dir), 1e-9);
        }
    }

    @Test
    @DisplayName("Directional-heavy scenarios distribute traffic correctly")
    void directionalHeavyDistributions() {
        TrafficScenario ns = TrafficScenario.fromPreset(ScenarioPreset.NORTH_SOUTH_HEAVY);
        assertTrue(ns.arrivalRates().get(Direction.NORTH) > ns.arrivalRates().get(Direction.EAST));
        assertTrue(ns.arrivalRates().get(Direction.SOUTH) > ns.arrivalRates().get(Direction.WEST));

        TrafficScenario ew = TrafficScenario.fromPreset(ScenarioPreset.EAST_WEST_HEAVY);
        assertTrue(ew.arrivalRates().get(Direction.EAST) > ew.arrivalRates().get(Direction.NORTH));
        assertTrue(ew.arrivalRates().get(Direction.WEST) > ew.arrivalRates().get(Direction.SOUTH));

        TrafficScenario uneven = TrafficScenario.fromPreset(ScenarioPreset.UNEVEN_TRAFFIC_DISTRIBUTION);
        long distinct = uneven.arrivalRates().values().stream().distinct().count();
        assertTrue(distinct >= 3, "Uneven distribution should have clearly distinct directional rates");
    }

    @Test
    @DisplayName("Emergency scenario schedules emergency vehicles from all four approaches")
    void emergencyScenarioSchedule() {
        List<com.trafficflow.config.EmergencyEvent> events =
                ScenarioPreset.EMERGENCY_VEHICLE.getEmergencyEvents();
        assertFalse(events.isEmpty());
        for (Direction dir : Direction.values()) {
            assertTrue(events.stream().anyMatch(e -> e.direction() == dir),
                    "Emergency scenario must include an event from " + dir);
        }
        assertTrue(events.stream().anyMatch(e -> e.vehicleType() == EmergencyVehicleType.AMBULANCE));
        assertTrue(events.stream().anyMatch(e -> e.vehicleType() == EmergencyVehicleType.FIRE_TRUCK));
        assertTrue(events.stream().anyMatch(e -> e.vehicleType() == EmergencyVehicleType.POLICE));
    }

    @Test
    @DisplayName("Custom scenario preserves operator-provided rates")
    void customScenario() {
        Map<Direction, Double> rates = new EnumMap<>(Direction.class);
        rates.put(Direction.NORTH, 5.0);
        rates.put(Direction.SOUTH, 10.0);
        rates.put(Direction.EAST, 15.0);
        rates.put(Direction.WEST, 20.0);

        TrafficScenario custom = TrafficScenario.custom("My Custom", rates);
        assertEquals(TrafficScenario.CUSTOM_ID, custom.id());
        assertEquals("My Custom", custom.displayName());
        assertEquals(20.0, custom.arrivalRates().get(Direction.WEST), 1e-9);
        assertThrows(UnsupportedOperationException.class, () ->
                custom.arrivalRates().put(Direction.NORTH, 99.0));
    }

    @Test
    @DisplayName("Scenario manager applies arrival rates to the simulation")
    void scenarioManagerAppliesRates() {
        SimulationConfig config = SimulationConfig.builder().duration(120.0).build();
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());
        ScenarioManager manager = new ScenarioManager(
                TrafficScenario.fromPreset(ScenarioPreset.NORTH_SOUTH_HEAVY));

        manager.applyTo(engine);

        assertEquals(30.0, engine.getSpawner().getArrivalRate(Direction.NORTH), 1e-9);
        assertEquals(6.0, engine.getSpawner().getArrivalRate(Direction.EAST), 1e-9);
    }

    @Test
    @DisplayName("Scheduled emergency events inject emergency vehicles at the right time")
    void scheduledEmergencyEventsTrigger() {
        SimulationConfig config = SimulationConfig.builder()
                .duration(30.0)
                .arrivalRate(Direction.NORTH, 0.0)
                .arrivalRate(Direction.SOUTH, 0.0)
                .arrivalRate(Direction.EAST, 0.0)
                .arrivalRate(Direction.WEST, 0.0)
                .build();
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());
        engine.start();

        Map<Direction, Double> zeroRates = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            zeroRates.put(dir, 0.0);
        }
        TrafficScenario scenario = TrafficScenario.custom("Emergency only", zeroRates,
                List.of(new com.trafficflow.config.EmergencyEvent(5.0, Direction.NORTH,
                        EmergencyVehicleType.AMBULANCE)));
        ScenarioManager manager = new ScenarioManager(scenario);
        manager.applyTo(engine);

        for (int i = 0; i < 100; i++) {
            engine.step();
            manager.update(engine);
        }

        assertEquals(1, manager.getFiredEventCount());
        assertFalse(engine.getIntersection().getEmergencyVehicles().isEmpty(),
                "Emergency vehicle must be injected into the simulation");
    }

    @Test
    @DisplayName("Changing scenario mid-simulation preserves existing vehicles and spacing")
    void midSimulationScenarioChangePreservesVehicles() {
        SimulationConfig config = ScenarioPreset.NORMAL_TRAFFIC.toConfig(99L);
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());
        ScenarioManager manager = new ScenarioManager(
                TrafficScenario.fromPreset(ScenarioPreset.NORMAL_TRAFFIC));
        manager.applyTo(engine);
        engine.start();

        for (int i = 0; i < 300; i++) {
            engine.step();
        }
        int activeBefore = engine.getIntersection().getTotalActiveVehicles();
        assertTrue(activeBefore > 0, "There should be active vehicles before the change");

        manager.changeScenario(engine, TrafficScenario.fromPreset(ScenarioPreset.RUSH_HOUR));

        assertEquals(activeBefore, engine.getIntersection().getTotalActiveVehicles(),
                "Changing scenario must not remove or reset existing vehicles");
        assertEquals(36.0, engine.getSpawner().getArrivalRate(Direction.NORTH), 1e-9);

        for (int i = 0; i < 50; i++) {
            engine.step();
            assertNoOverlaps(engine);
        }
    }

    private void assertNoOverlaps(SimulationEngine engine) {
        for (Direction dir : Direction.values()) {
            List<Vehicle> vehicles = engine.getIntersection().getApproach(dir).getVehicles();
            for (int i = 1; i < vehicles.size(); i++) {
                Vehicle leader = vehicles.get(i - 1);
                Vehicle follower = vehicles.get(i);
                double gap = leader.getPosition() - leader.getLength() - follower.getPosition();
                assertTrue(gap >= -1e-6, "Vehicles must not overlap after scenario change on " + dir);
                assertTrue(Double.isFinite(follower.getPosition()));
            }
        }
    }

    @Test
    @DisplayName("Identical seeds and scenarios produce deterministic results")
    void identicalSeedsProduceDeterministicResults() {
        SimulationConfig configA = ScenarioPreset.NORMAL_TRAFFIC.toConfig(2024L);
        SimulationConfig configB = ScenarioPreset.NORMAL_TRAFFIC.toConfig(2024L);

        SimulationEngine engineA = new SimulationEngine(configA, new FixedTimeController());
        SimulationEngine engineB = new SimulationEngine(configB, new FixedTimeController());
        engineA.start();
        engineB.start();

        for (int i = 0; i < 400; i++) {
            engineA.step();
            engineB.step();
        }

        SimulationSnapshot a = engineA.createSnapshot();
        SimulationSnapshot b = engineB.createSnapshot();

        assertEquals(a.simulationTime(), b.simulationTime(), 1e-9);
        assertEquals(a.totalVehiclesGenerated(), b.totalVehiclesGenerated());
        assertEquals(a.totalVehiclesProcessed(), b.totalVehiclesProcessed());
        assertEquals(a.currentPhase(), b.currentPhase());

        for (Direction dir : Direction.values()) {
            List<VehicleSnapshot> listA = a.activeVehicles().get(dir);
            List<VehicleSnapshot> listB = b.activeVehicles().get(dir);
            assertEquals(listA.size(), listB.size(), "Vehicle count mismatch for " + dir);
            for (int i = 0; i < listA.size(); i++) {
                assertEquals(listA.get(i).position(), listB.get(i).position(), 1e-9,
                        "Deterministic positions must match for " + dir);
                assertEquals(listA.get(i).id(), listB.get(i).id());
            }
        }
    }
}
