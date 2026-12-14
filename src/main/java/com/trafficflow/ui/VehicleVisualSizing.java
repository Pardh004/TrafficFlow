package com.trafficflow.ui;

import com.trafficflow.model.VehicleSnapshot;

/**
 * Pure visual sizing for top-down vehicles.
 *
 * <p>This class only computes how large a vehicle should be drawn. It never
 * changes the vehicle's simulation length, position, speed or following gap.
 * The upper bound is derived from the same spacing relationship the simulation
 * uses (leader half-length + desired gap + shortest follower half-length), so a
 * slightly enlarged silhouette still leaves visible space between queued cars.</p>
 */
final class VehicleVisualSizing {

    /** Default desired following gap used by the simulation configuration. */
    static final double DESIRED_GAP_METERS = 8.0;
    /** Shortest ordinary vehicle length, used as the conservative follower. */
    static final double MIN_FOLLOWER_LENGTH_METERS = 4.5;

    /**
     * Keep a clearly visible share of the centre-to-centre queue distance free.
     * The geometry change supplies the extra pixels; this ratio turns them into
     * a consistent gap on every approach.
     */
    static final double SAFETY_RATIO = 0.85;

    /** Original visual floor (14 px) plus a ~30-40% enlargement target. */
    static final double BASE_VISUAL_LENGTH = 14.0;
    static final double LENGTH_GAIN = 4.0;
    static final double EMERGENCY_GAIN = 1.18;

    static final double MAX_NORMAL_LENGTH = 34.0;
    static final double MAX_EMERGENCY_LENGTH = 40.0;

    static final double WIDTH_RATIO = 0.50;
    static final double EMERGENCY_WIDTH_RATIO = 0.52;

    record Size(double length, double width) {
    }

    private VehicleVisualSizing() {
    }

    static Size compute(VehicleSnapshot vehicle, double metersToPixels) {
        if (metersToPixels <= 0.0) {
            return new Size(BASE_VISUAL_LENGTH, BASE_VISUAL_LENGTH * WIDTH_RATIO);
        }

        // Centre-to-centre distance to the closest possible follower: this is
        // the exact quantity that decides whether two queued silhouettes fit.
        double safeSpacingMeters = vehicle.length() / 2.0
                + DESIRED_GAP_METERS
                + MIN_FOLLOWER_LENGTH_METERS / 2.0;
        double maxSafeLength = safeSpacingMeters * metersToPixels * SAFETY_RATIO;

        double target = Math.max(BASE_VISUAL_LENGTH,
                vehicle.length() * metersToPixels * LENGTH_GAIN);
        if (vehicle.isEmergency()) {
            target *= EMERGENCY_GAIN;
        }

        double maxLength = Math.min(maxSafeLength,
                vehicle.isEmergency() ? MAX_EMERGENCY_LENGTH : MAX_NORMAL_LENGTH);
        double length = Math.min(target, maxLength);

        // Always draw at least the original floor when the lane can fit it.
        double floor = Math.min(BASE_VISUAL_LENGTH, maxSafeLength);
        length = Math.max(length, floor);

        double widthRatio = vehicle.isEmergency() ? EMERGENCY_WIDTH_RATIO : WIDTH_RATIO;
        return new Size(length, Math.max(1.0, length * widthRatio));
    }
}
