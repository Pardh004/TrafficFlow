package com.trafficflow.ui;

import com.trafficflow.model.Direction;

/**
 * Responsive geometry for the four-way intersection.
 *
 * <p>All canvas renderers derive their coordinates from this immutable record so
 * road markings, vehicles, signal heads and badges stay aligned at every window
 * size. The road width and scale formula is unchanged from the original view,
 * preserving the established coordinate system.</p>
 */
record IntersectionGeometry(
        double width,
        double height,
        double cx,
        double cy,
        double scale,
        double roadWidth,
        double halfRoad,
        double crosswalkWidth,
        double stopLineGap,
        double northStopY,
        double southStopY,
        double westStopX,
        double eastStopX,
        double curbThickness,
        double entranceInset
) {

    // Narrower than the original 150 px base so the fixed canvas height yields
    // more pixels per simulated metre on every approach. This preserves the
    // enlarged vehicle size while restoring a visible gap between queued cars.
    static final double BASE_ROAD_WIDTH = 100.0;
    static final double BASE_CROSSWALK_WIDTH = 24.0;
    static final double BASE_STOP_LINE_GAP = 4.0;

    static IntersectionGeometry of(double width, double height) {
        double w = Math.max(0.0, width);
        double h = Math.max(0.0, height);

        double scale = Math.min(w, h) / 700.0;
        scale = Math.max(0.65, Math.min(scale, 2.5));

        double roadWidth = BASE_ROAD_WIDTH * scale;
        double halfRoad = roadWidth / 2.0;
        double crosswalkWidth = BASE_CROSSWALK_WIDTH * scale;
        double stopLineGap = BASE_STOP_LINE_GAP * scale;

        double cx = w / 2.0;
        double cy = h / 2.0;

        double northStopY = cy - halfRoad - crosswalkWidth - stopLineGap;
        double southStopY = cy + halfRoad + crosswalkWidth + stopLineGap;
        double westStopX = cx - halfRoad - crosswalkWidth - stopLineGap;
        double eastStopX = cx + halfRoad + crosswalkWidth + stopLineGap;

        double curbThickness = Math.max(3.0, 5.0 * scale);
        double entranceInset = Math.max(24.0, 34.0 * scale);

        return new IntersectionGeometry(
                w, h, cx, cy, scale, roadWidth, halfRoad,
                crosswalkWidth, stopLineGap,
                northStopY, southStopY, westStopX, eastStopX,
                curbThickness, entranceInset);
    }

    double laneCenterX(Direction direction) {
        return switch (direction) {
            case NORTH -> cx - halfRoad * 0.5;
            case SOUTH -> cx + halfRoad * 0.5;
            case EAST, WEST -> cx;
        };
    }

    double laneCenterY(Direction direction) {
        return switch (direction) {
            case WEST -> cy + halfRoad * 0.5;
            case EAST -> cy - halfRoad * 0.5;
            case NORTH, SOUTH -> cy;
        };
    }

    /** Pixels per metre along an approach, preserving the 150 m model approach. */
    double metersToPixels(Direction direction) {
        double usable = switch (direction) {
            case NORTH -> northStopY - entranceInset;
            case SOUTH -> height - southStopY - entranceInset;
            case WEST -> westStopX - entranceInset;
            case EAST -> width - eastStopX - entranceInset;
        };
        return Math.max(0.0001, usable / 150.0);
    }

    /**
     * Single pixels-per-metre value used for vehicle body sizing in every
     * direction. Taking the minimum of the four approach mappings guarantees
     * that a vehicle drawn with this scale cannot consume the queue spacing on
     * the tightest approach.
     */
    double uniformMetersToPixels() {
        return Math.min(
                Math.min(metersToPixels(Direction.NORTH), metersToPixels(Direction.SOUTH)),
                Math.min(metersToPixels(Direction.WEST), metersToPixels(Direction.EAST)));
    }

    double northCrosswalkOuterY() {
        return cy - halfRoad - crosswalkWidth;
    }

    double southCrosswalkOuterY() {
        return cy + halfRoad + crosswalkWidth;
    }

    double westCrosswalkOuterX() {
        return cx - halfRoad - crosswalkWidth;
    }

    double eastCrosswalkOuterX() {
        return cx + halfRoad + crosswalkWidth;
    }
}
