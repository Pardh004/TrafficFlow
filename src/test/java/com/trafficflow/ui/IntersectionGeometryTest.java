package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IntersectionGeometryTest {

    private static final double EPS = 1e-6;

    @Test
    @DisplayName("Scale is clamped to the supported responsive range")
    void scaleIsClamped() {
        assertEquals(0.65, IntersectionGeometry.of(100, 100).scale(), EPS);
        assertEquals(2.5, IntersectionGeometry.of(5000, 5000).scale(), EPS);
        assertEquals(1.0, IntersectionGeometry.of(700, 700).scale(), EPS);
    }

    @Test
    @DisplayName("Stop lines stay ordered around the intersection at every size")
    void stopLinesRemainOrdered() {
        double[][] sizes = {
                {600, 400}, {700, 700}, {1180, 760}, {1440, 900}, {2600, 1800}
        };
        for (double[] size : sizes) {
            IntersectionGeometry g = IntersectionGeometry.of(size[0], size[1]);
            double left = g.cx() - g.halfRoad();
            double right = g.cx() + g.halfRoad();
            double top = g.cy() - g.halfRoad();
            double bottom = g.cy() + g.halfRoad();

            assertTrue(g.northStopY() < top, "North stop line must sit outside the box");
            assertTrue(g.southStopY() > bottom, "South stop line must sit outside the box");
            assertTrue(g.westStopX() < left, "West stop line must sit outside the box");
            assertTrue(g.eastStopX() > right, "East stop line must sit outside the box");

            assertTrue(g.northCrosswalkOuterY() > g.northStopY());
            assertTrue(g.southCrosswalkOuterY() < g.southStopY());
            assertTrue(g.westCrosswalkOuterX() > g.westStopX());
            assertTrue(g.eastCrosswalkOuterX() < g.eastStopX());
            assertTrue(left > 0 && right < g.width() && top > 0 && bottom < g.height());
        }
    }

    @Test
    @DisplayName("Every approach maps 150 simulation metres into its available canvas run")
    void approachScaleMatchesAvailableRun() {
        IntersectionGeometry g = IntersectionGeometry.of(1440, 900);
        assertEquals(g.northStopY() - 150.0 * g.metersToPixels(Direction.NORTH),
                g.entranceInset(), 0.01);
        assertEquals(g.southStopY() + 150.0 * g.metersToPixels(Direction.SOUTH),
                g.height() - g.entranceInset(), 0.01);
        assertEquals(g.westStopX() - 150.0 * g.metersToPixels(Direction.WEST),
                g.entranceInset(), 0.01);
        assertEquals(g.eastStopX() + 150.0 * g.metersToPixels(Direction.EAST),
                g.width() - g.entranceInset(), 0.01);
    }

    @Test
    @DisplayName("Spawn inset keeps the longest vehicle fully on-canvas")
    void entranceInsetClearsVehicleLength() {
        for (double[] size : new double[][]{{1180, 760}, {1440, 900}, {2200, 1400}}) {
            IntersectionGeometry g = IntersectionGeometry.of(size[0], size[1]);
            assertTrue(g.entranceInset() >= 20.0,
                    "Emergency vehicles are at least 20 px long");
            for (Direction direction : Direction.values()) {
                assertTrue(g.metersToPixels(direction) > 0.0);
            }
        }
    }

    @Test
    @DisplayName("One uniform vehicle scale is used across all four approaches")
    void uniformVehicleScaleIsTheTightestApproach() {
        for (double[] size : new double[][]{{1180, 760}, {1440, 900}, {2200, 1400}}) {
            IntersectionGeometry g = IntersectionGeometry.of(size[0], size[1]);
            double expected = Math.min(
                    Math.min(g.metersToPixels(Direction.NORTH), g.metersToPixels(Direction.SOUTH)),
                    Math.min(g.metersToPixels(Direction.WEST), g.metersToPixels(Direction.EAST)));
            assertEquals(expected, g.uniformMetersToPixels(), EPS);
            assertTrue(g.uniformMetersToPixels() > 0.0);
        }
    }

    @Test
    @DisplayName("Lane centres stay inside the asphalt at every size")
    void laneCentresStayInsideRoad() {
        IntersectionGeometry g = IntersectionGeometry.of(1440, 900);
        double left = g.cx() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double bottom = g.cy() + g.halfRoad();

        assertTrue(g.laneCenterX(Direction.NORTH) > left && g.laneCenterX(Direction.NORTH) < g.cx());
        assertTrue(g.laneCenterX(Direction.SOUTH) > g.cx() && g.laneCenterX(Direction.SOUTH) < right);
        assertTrue(g.laneCenterY(Direction.WEST) > g.cy() && g.laneCenterY(Direction.WEST) < bottom);
        assertTrue(g.laneCenterY(Direction.EAST) > top && g.laneCenterY(Direction.EAST) < g.cy());
    }
}
