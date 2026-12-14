package com.trafficflow.model;

import com.trafficflow.config.SimulationConfig;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.engine.SimulationEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VehicleSpacingTest {

    private static final double EPS = 1e-6;
    private static final double MIN_GAP = 3.0;
    private static final double HEADWAY = 0.8;
    private static final double MAX_SPACING = 10.0;
    private static final double CRUISE = 10.0;
    private static final double DESIRED_GAP = MIN_GAP >= CRUISE * HEADWAY ? MIN_GAP : CRUISE * HEADWAY;

    private ApproachLane standardLane(Direction direction) {
        return new ApproachLane(direction, 200.0, 150.0, MIN_GAP, HEADWAY, MAX_SPACING, CRUISE);
    }

    private ApproachLane longLane(Direction direction) {
        return new ApproachLane(direction, 500.0, 450.0, MIN_GAP, HEADWAY, MAX_SPACING, CRUISE);
    }

    private Vehicle vehicle(int id, Direction direction, double position) {
        Vehicle v = new Vehicle(id, direction, 0.0, CRUISE, 4.5);
        v.setPosition(position);
        return v;
    }

    private void assertNoOverlapAndOrdering(ApproachLane lane, double minimumGap) {
        List<Vehicle> vehicles = lane.getVehicles();
        for (int i = 0; i < vehicles.size(); i++) {
            Vehicle v = vehicles.get(i);
            assertTrue(Double.isFinite(v.getPosition()), "Position must be finite");
            assertTrue(v.getPosition() >= 0.0, "Position must never become negative");

            if (i > 0) {
                Vehicle leader = vehicles.get(i - 1);
                Vehicle follower = vehicles.get(i);
                double gap = leader.getPosition() - leader.getLength() - follower.getPosition();
                assertTrue(gap >= minimumGap - EPS,
                        "Following gap " + gap + " must not fall below minimum " + minimumGap);
                assertTrue(follower.getPosition() < leader.getPosition(),
                        "A follower must never overtake or occupy the leader's position");
            }
        }
    }

    @Test
    @DisplayName("Moving vehicles keep the desired headway gap and never overtake")
    void movingVehiclesKeepDesiredGap() {
        ApproachLane lane = longLane(Direction.NORTH);
        Vehicle v1 = vehicle(1, Direction.NORTH, 50.0);
        Vehicle v2 = vehicle(2, Direction.NORTH, 50.0 - 4.5 - DESIRED_GAP);
        Vehicle v3 = vehicle(3, Direction.NORTH, 50.0 - 2 * (4.5 + DESIRED_GAP));
        lane.insertVehicle(v1);
        lane.insertVehicle(v2);
        lane.insertVehicle(v3);

        for (int i = 0; i < 10; i++) {
            lane.update(1.0, SignalColor.GREEN, i + 1);
        }

        assertTrue(v1.getPosition() > v2.getPosition());
        assertTrue(v2.getPosition() > v3.getPosition());
        assertEquals(DESIRED_GAP, v1.getPosition() - v1.getLength() - v2.getPosition(), EPS);
        assertEquals(DESIRED_GAP, v2.getPosition() - v2.getLength() - v3.getPosition(), EPS);
        assertFalse(v1.isStopped());
        assertFalse(v2.isStopped());
        assertFalse(v3.isStopped());
        assertNoOverlapAndOrdering(lane, MIN_GAP);
    }

    @Test
    @DisplayName("Stationary queue forms consistent spacing with no overlap")
    void stationaryQueueHasConsistentSpacing() {
        ApproachLane lane = standardLane(Direction.NORTH);
        Vehicle v1 = vehicle(1, Direction.NORTH, 120.0);
        Vehicle v2 = vehicle(2, Direction.NORTH, 100.0);
        Vehicle v3 = vehicle(3, Direction.NORTH, 80.0);
        Vehicle v4 = vehicle(4, Direction.NORTH, 60.0);
        lane.insertVehicle(v1);
        lane.insertVehicle(v2);
        lane.insertVehicle(v3);
        lane.insertVehicle(v4);

        for (int i = 0; i < 15; i++) {
            lane.update(1.0, SignalColor.RED, i + 1);
        }

        assertEquals(150.0, v1.getPosition(), EPS);
        assertEquals(137.5, v2.getPosition(), EPS);
        assertEquals(125.0, v3.getPosition(), EPS);
        assertEquals(112.5, v4.getPosition(), EPS);

        assertTrue(v1.isStopped());
        assertTrue(v2.isStopped());
        assertTrue(v3.isStopped());
        assertTrue(v4.isStopped());
        assertEquals(4, lane.getQueueLength());
        assertNoOverlapAndOrdering(lane, MIN_GAP);
    }

    @Test
    @DisplayName("Queued vehicles release smoothly and all clear after green")
    void queueReleasesAfterGreen() {
        ApproachLane lane = standardLane(Direction.NORTH);
        lane.insertVehicle(vehicle(1, Direction.NORTH, 120.0));
        lane.insertVehicle(vehicle(2, Direction.NORTH, 100.0));
        lane.insertVehicle(vehicle(3, Direction.NORTH, 80.0));
        lane.insertVehicle(vehicle(4, Direction.NORTH, 60.0));

        for (int i = 0; i < 15; i++) {
            lane.update(1.0, SignalColor.RED, i + 1);
        }
        assertEquals(4, lane.getQueueLength());

        for (int i = 0; i < 15; i++) {
            lane.update(1.0, SignalColor.GREEN, 16 + i);
            assertNoOverlapAndOrdering(lane, MIN_GAP);
        }

        assertTrue(lane.getVehicles().isEmpty(), "No vehicle may remain permanently blocked");
        assertEquals(4, lane.getClearedVehicleCount());
    }

    @Test
    @DisplayName("Spawner entrance waits for the desired following gap")
    void spawnSpacingRespectsFollowingGap() {
        ApproachLane lane = standardLane(Direction.NORTH);
        Vehicle v1 = new Vehicle(1, Direction.NORTH, 0.0, CRUISE, 4.5);

        assertTrue(lane.canSpawnVehicle());
        assertTrue(lane.tryAddVehicle(v1));
        assertFalse(lane.canSpawnVehicle(), "Immediate second spawn would overlap the first vehicle");

        lane.update(1.0, SignalColor.GREEN, 1.0);
        assertFalse(lane.canSpawnVehicle(), "Entrance must remain blocked until the desired gap exists");

        lane.update(1.0, SignalColor.GREEN, 2.0);
        assertTrue(lane.canSpawnVehicle());

        Vehicle v2 = new Vehicle(2, Direction.NORTH, 2.0, CRUISE, 4.5);
        assertTrue(lane.tryAddVehicle(v2));
        assertEquals(0.0, v2.getPosition(), EPS);
        assertTrue(v1.getPosition() - v1.getLength() - v2.getPosition() >= DESIRED_GAP - EPS);
        assertNoOverlapAndOrdering(lane, MIN_GAP);
    }

    @Test
    @DisplayName("All four approach directions share the same spacing behaviour")
    void fourDirectionsBehaveConsistently() {
        for (Direction direction : Direction.values()) {
            ApproachLane lane = standardLane(direction);
            lane.insertVehicle(vehicle(1, direction, 120.0));
            lane.insertVehicle(vehicle(2, direction, 100.0));
            lane.insertVehicle(vehicle(3, direction, 80.0));

            for (int i = 0; i < 15; i++) {
                lane.update(1.0, SignalColor.RED, i + 1);
            }

            List<Vehicle> vehicles = lane.getVehicles();
            assertEquals(3, vehicles.size(), direction + " should retain all vehicles");
            assertEquals(150.0, vehicles.get(0).getPosition(), EPS, direction + " lead at stop line");
            assertEquals(137.5, vehicles.get(1).getPosition(), EPS, direction + " second vehicle gap");
            assertEquals(125.0, vehicles.get(2).getPosition(), EPS, direction + " third vehicle gap");
            assertNoOverlapAndOrdering(lane, MIN_GAP);

            for (Vehicle v : vehicles) {
                assertTrue(v.getPosition() >= 0.0);
                assertTrue(v.getWaitTime() >= 0.0);
            }
        }
    }

    @Test
    @DisplayName("Desired gap follows headway, minimum and maximum bounds")
    void desiredGapRespectsConfiguredBounds() {
        assertEquals(8.0, standardLane(Direction.NORTH).getDesiredFollowingGap(), EPS);

        ApproachLane slowLane = new ApproachLane(Direction.NORTH, 200.0, 150.0,
                3.0, 0.8, 10.0, 1.0);
        assertEquals(3.0, slowLane.getDesiredFollowingGap(), EPS,
                "Low speed must fall back to the minimum gap");

        ApproachLane fastLane = new ApproachLane(Direction.NORTH, 200.0, 150.0,
                3.0, 0.8, 10.0, 20.0);
        assertEquals(10.0, fastLane.getDesiredFollowingGap(), EPS,
                "High speed must be capped at the preferred maximum spacing");

        ApproachLane conflictingLane = new ApproachLane(Direction.NORTH, 200.0, 150.0,
                6.0, 0.8, 4.0, 10.0);
        assertEquals(6.0, conflictingLane.getDesiredFollowingGap(), EPS,
                "Preferred spacing must never reduce the minimum safety gap");
    }

    @Test
    @DisplayName("Engine derives lane spacing parameters from SimulationConfig")
    void engineUsesConfiguredSpacing() {
        SimulationConfig config = SimulationConfig.builder()
                .minimumGap(3.5)
                .timeHeadway(1.2)
                .maximumSpacing(14.0)
                .build();
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());

        ApproachLane lane = engine.getIntersection().getApproach(Direction.NORTH);
        assertEquals(3.5, lane.getMinimumGap(), EPS);
        assertEquals(1.2, lane.getTimeHeadway(), EPS);
        assertEquals(14.0, lane.getMaximumSpacing(), EPS);
        assertEquals(12.0, lane.getDesiredFollowingGap(), EPS);
    }

    @Test
    @DisplayName("Long-running spawned traffic never overlaps on any approach")
    void longRunningTrafficNeverOverlaps() {
        SimulationConfig config = SimulationConfig.builder()
                .duration(120.0)
                .timeStep(0.1)
                .arrivalRate(Direction.NORTH, 60.0)
                .arrivalRate(Direction.SOUTH, 60.0)
                .arrivalRate(Direction.EAST, 60.0)
                .arrivalRate(Direction.WEST, 60.0)
                .minimumGap(MIN_GAP)
                .timeHeadway(HEADWAY)
                .maximumSpacing(MAX_SPACING)
                .seed(2026L)
                .build();

        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());
        engine.start();

        for (int tick = 0; tick < 1200; tick++) {
            engine.step();
            for (Direction direction : Direction.values()) {
                assertNoOverlapAndOrdering(engine.getIntersection().getApproach(direction), MIN_GAP);
            }
        }

        assertTrue(engine.getSpawner().getTotalVehiclesGenerated() > 0);
        assertTrue(engine.getIntersection().getTotalActiveVehicles() > 0);
    }

    @Test
    @DisplayName("Mixed vehicle lengths keep the desired gap on all four approaches")
    void mixedLengthQueueMaintainsGapsOnAllFourDirections() {
        for (Direction direction : Direction.values()) {
            ApproachLane lane = standardLane(direction);
            Vehicle v1 = vehicleWithLength(1, direction, 150.0, 4.5);
            Vehicle v2 = vehicleWithLength(2, direction, 137.5, 5.6);
            Vehicle v3 = vehicleWithLength(3, direction, 123.9, 8.5);
            Vehicle v4 = vehicleWithLength(4, direction, 107.4, 4.5);
            Vehicle v5 = vehicleWithLength(5, direction, 94.9, 4.5);
            lane.insertVehicle(v1);
            lane.insertVehicle(v2);
            lane.insertVehicle(v3);
            lane.insertVehicle(v4);
            lane.insertVehicle(v5);

            for (int tick = 0; tick < 15; tick++) {
                lane.update(1.0, SignalColor.RED, tick + 1);
            }

            assertEquals(150.0, v1.getPosition(), EPS, direction + " lead at stop line");
            assertEquals(137.5, v2.getPosition(), EPS, direction + " second vehicle");
            assertEquals(123.9, v3.getPosition(), EPS, direction + " third vehicle");
            assertEquals(107.4, v4.getPosition(), EPS, direction + " fourth vehicle");
            assertEquals(94.9, v5.getPosition(), EPS, direction + " fifth vehicle");
            assertEquals(5, lane.getQueueLength(), direction + " queue count");
            assertEquals(DESIRED_GAP, v1.getPosition() - v1.getLength() - v2.getPosition(), EPS);
            assertEquals(DESIRED_GAP, v2.getPosition() - v2.getLength() - v3.getPosition(), EPS);
            assertEquals(DESIRED_GAP, v3.getPosition() - v3.getLength() - v4.getPosition(), EPS);
            assertEquals(DESIRED_GAP, v4.getPosition() - v4.getLength() - v5.getPosition(), EPS);
            assertNoOverlapAndOrdering(lane, MIN_GAP);
        }
    }

    @Test
    @DisplayName("Mixed-length queues release in order after green on all four approaches")
    void mixedLengthQueueReleasesAfterGreenOnAllFourDirections() {
        for (Direction direction : Direction.values()) {
            ApproachLane lane = standardLane(direction);
            lane.insertVehicle(vehicleWithLength(1, direction, 150.0, 4.5));
            lane.insertVehicle(vehicleWithLength(2, direction, 137.5, 5.6));
            lane.insertVehicle(vehicleWithLength(3, direction, 123.9, 8.5));
            lane.insertVehicle(vehicleWithLength(4, direction, 107.4, 4.5));

            for (int tick = 0; tick < 15; tick++) {
                lane.update(1.0, SignalColor.RED, tick + 1);
            }
            assertEquals(4, lane.getQueueLength(), direction + " queue before green");

            for (int tick = 0; tick < 60; tick++) {
                lane.update(1.0, SignalColor.GREEN, 16 + tick);
                assertNoOverlapAndOrdering(lane, MIN_GAP);
            }

            assertTrue(lane.getVehicles().isEmpty(),
                    direction + " queue must fully clear after green");
            assertEquals(4, lane.getClearedVehicleCount(), direction + " cleared count");
        }
    }

    @Test
    @DisplayName("Stepping the same mixed-length queue twice is deterministic")
    void mixedLengthSteppingIsDeterministic() {
        for (Direction direction : Direction.values()) {
            ApproachLane first = standardLane(direction);
            ApproachLane second = standardLane(direction);
            for (ApproachLane lane : List.of(first, second)) {
                lane.insertVehicle(vehicleWithLength(1, direction, 150.0, 4.5));
                lane.insertVehicle(vehicleWithLength(2, direction, 137.5, 5.6));
                lane.insertVehicle(vehicleWithLength(3, direction, 123.9, 8.5));
            }

            for (int tick = 0; tick < 30; tick++) {
                SignalColor signal = (tick < 15) ? SignalColor.RED : SignalColor.GREEN;
                first.update(0.5, signal, tick * 0.5);
                second.update(0.5, signal, tick * 0.5);

                List<Vehicle> firstVehicles = first.getVehicles();
                List<Vehicle> secondVehicles = second.getVehicles();
                assertEquals(firstVehicles.size(), secondVehicles.size());
                for (int i = 0; i < firstVehicles.size(); i++) {
                    assertEquals(firstVehicles.get(i).getPosition(),
                            secondVehicles.get(i).getPosition(), EPS,
                            direction + " vehicle " + i + " diverged at tick " + tick);
                }
            }
        }
    }

    private Vehicle vehicleWithLength(int id, Direction direction,
                                      double position, double length) {
        Vehicle vehicle = new Vehicle(id, direction, 0.0, CRUISE, length);
        vehicle.setPosition(position);
        return vehicle;
    }

    @Test
    @DisplayName("Invalid following parameters are rejected")
    void invalidFollowingParametersAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ApproachLane(Direction.NORTH, 200.0, 150.0, -1.0, 0.8, 10.0, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ApproachLane(Direction.NORTH, 200.0, 150.0, 3.0, -0.1, 10.0, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ApproachLane(Direction.NORTH, 200.0, 150.0, 3.0, 0.8, 0.0, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> new ApproachLane(Direction.NORTH, 200.0, 150.0, 3.0, 0.8, 10.0, 0.0));
    }
}
