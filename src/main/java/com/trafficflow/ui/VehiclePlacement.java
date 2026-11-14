package com.trafficflow.ui;

import com.trafficflow.model.ApproachLane;
import com.trafficflow.model.Direction;

/**
 * Pure placement/orientation math shared by all four approaches.
 *
 * <p>The simulation stores each vehicle's front position in metres from the
 * approach entrance. This helper converts that position into a canvas centre
 * point and a rotation. The vehicle body is always drawn in the same local
 * coordinate frame and only rotated, so a horizontal car is exactly the same
 * car as a vertical one.</p>
 */
final class VehiclePlacement {

    record Placed(double centerX, double centerY, double rotation) {
    }

    private VehiclePlacement() {
    }

    static Placed compute(Direction direction, double position,
                          double visualLength, IntersectionGeometry geometry) {
        double stopLine = ApproachLane.DEFAULT_STOP_LINE_POSITION;
        double pixelsPerMeter = geometry.metersToPixels(direction);
        double frontX;
        double frontY;
        double rotation;

        switch (direction) {
            case NORTH -> {
                frontX = geometry.laneCenterX(direction);
                frontY = geometry.northStopY() - (stopLine - position) * pixelsPerMeter;
                rotation = 90.0;
            }
            case SOUTH -> {
                frontX = geometry.laneCenterX(direction);
                frontY = geometry.southStopY() + (stopLine - position) * pixelsPerMeter;
                rotation = 270.0;
            }
            case WEST -> {
                frontX = geometry.westStopX() - (stopLine - position) * pixelsPerMeter;
                frontY = geometry.laneCenterY(direction);
                rotation = 0.0;
            }
            case EAST -> {
                frontX = geometry.eastStopX() + (stopLine - position) * pixelsPerMeter;
                frontY = geometry.laneCenterY(direction);
                rotation = 180.0;
            }
            default -> throw new IllegalStateException("Unexpected direction: " + direction);
        }

        double half = visualLength / 2.0;
        double centerX;
        double centerY;
        switch (direction) {
            case NORTH -> {
                centerX = frontX;
                centerY = frontY - half;
            }
            case SOUTH -> {
                centerX = frontX;
                centerY = frontY + half;
            }
            case WEST -> {
                centerX = frontX - half;
                centerY = frontY;
            }
            case EAST -> {
                centerX = frontX + half;
                centerY = frontY;
            }
            default -> throw new IllegalStateException("Unexpected direction: " + direction);
        }
        return new Placed(centerX, centerY, rotation);
    }
}
