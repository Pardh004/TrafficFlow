package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehiclePlacementTest {

    private static final double EPS = 1e-6;
    private static final double LENGTH = 18.0;
    private static final double HALF = LENGTH / 2.0;

    @Test
    @DisplayName("Every approach uses a pure rotation of the same body frame")
    void rotationsAreConsistent() {
        IntersectionGeometry g = IntersectionGeometry.of(1200, 800);
        assertEquals(90.0, VehiclePlacement.compute(Direction.NORTH, 100, LENGTH, g).rotation(), EPS);
        assertEquals(270.0, VehiclePlacement.compute(Direction.SOUTH, 100, LENGTH, g).rotation(), EPS);
        assertEquals(0.0, VehiclePlacement.compute(Direction.WEST, 100, LENGTH, g).rotation(), EPS);
        assertEquals(180.0, VehiclePlacement.compute(Direction.EAST, 100, LENGTH, g).rotation(), EPS);
    }

    @Test
    @DisplayName("Vehicles stay centred in their lanes in all four directions")
    void laneAlignmentIsCorrect() {
        IntersectionGeometry g = IntersectionGeometry.of(1200, 800);
        assertEquals(g.laneCenterX(Direction.NORTH),
                VehiclePlacement.compute(Direction.NORTH, 100, LENGTH, g).centerX(), EPS);
        assertEquals(g.laneCenterX(Direction.SOUTH),
                VehiclePlacement.compute(Direction.SOUTH, 100, LENGTH, g).centerX(), EPS);
        assertEquals(g.laneCenterY(Direction.WEST),
                VehiclePlacement.compute(Direction.WEST, 100, LENGTH, g).centerY(), EPS);
        assertEquals(g.laneCenterY(Direction.EAST),
                VehiclePlacement.compute(Direction.EAST, 100, LENGTH, g).centerY(), EPS);
    }

    @Test
    @DisplayName("Increasing the model position moves the vehicle toward the intersection")
    void movementDirectionIsCorrect() {
        IntersectionGeometry g = IntersectionGeometry.of(1200, 800);
        VehiclePlacement.Placed n0 = VehiclePlacement.compute(Direction.NORTH, 100, LENGTH, g);
        VehiclePlacement.Placed n1 = VehiclePlacement.compute(Direction.NORTH, 110, LENGTH, g);
        VehiclePlacement.Placed s0 = VehiclePlacement.compute(Direction.SOUTH, 100, LENGTH, g);
        VehiclePlacement.Placed s1 = VehiclePlacement.compute(Direction.SOUTH, 110, LENGTH, g);
        VehiclePlacement.Placed w0 = VehiclePlacement.compute(Direction.WEST, 100, LENGTH, g);
        VehiclePlacement.Placed w1 = VehiclePlacement.compute(Direction.WEST, 110, LENGTH, g);
        VehiclePlacement.Placed e0 = VehiclePlacement.compute(Direction.EAST, 100, LENGTH, g);
        VehiclePlacement.Placed e1 = VehiclePlacement.compute(Direction.EAST, 110, LENGTH, g);

        assertTrue(n1.centerY() > n0.centerY(), "North traffic must move down-screen");
        assertTrue(s1.centerY() < s0.centerY(), "South traffic must move up-screen");
        assertTrue(w1.centerX() > w0.centerX(), "West traffic must move right-screen");
        assertTrue(e1.centerX() < e0.centerX(), "East traffic must move left-screen");
    }

    @Test
    @DisplayName("The vehicle front lands exactly on the stop line at position 150 m")
    void stopLineAlignmentIsCorrect() {
        IntersectionGeometry g = IntersectionGeometry.of(1200, 800);
        assertEquals(g.northStopY() - HALF,
                VehiclePlacement.compute(Direction.NORTH, 150, LENGTH, g).centerY(), EPS);
        assertEquals(g.southStopY() + HALF,
                VehiclePlacement.compute(Direction.SOUTH, 150, LENGTH, g).centerY(), EPS);
        assertEquals(g.westStopX() - HALF,
                VehiclePlacement.compute(Direction.WEST, 150, LENGTH, g).centerX(), EPS);
        assertEquals(g.eastStopX() + HALF,
                VehiclePlacement.compute(Direction.EAST, 150, LENGTH, g).centerX(), EPS);
    }

    @Test
    @DisplayName("Placement stays finite for spawn, queue and intersection positions")
    void placementIsFiniteAcrossTheApproach() {
        IntersectionGeometry g = IntersectionGeometry.of(1180, 760);
        for (Direction direction : Direction.values()) {
            for (double position : new double[]{0.0, 75.0, 150.0, 180.0, 200.0}) {
                VehiclePlacement.Placed placed = VehiclePlacement.compute(
                        direction, position, LENGTH, g);
                assertTrue(Double.isFinite(placed.centerX()));
                assertTrue(Double.isFinite(placed.centerY()));
                assertTrue(Double.isFinite(placed.rotation()));
            }
        }
    }
}
