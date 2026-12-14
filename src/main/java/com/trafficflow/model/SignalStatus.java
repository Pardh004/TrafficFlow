package com.trafficflow.model;

import java.util.Objects;

/**
 * Immutable, point-in-time signal status for a single approach direction.
 *
 * <p>This is the single source of truth the UI uses to render countdowns. All
 * values originate from the simulation controller and are captured in the same
 * tick as the rest of the snapshot, so the display never drifts from the engine.</p>
 *
 * @param direction              approach direction
 * @param phase                  intersection traffic phase at capture time
 * @param color                  active lamp colour for this direction
 * @param remainingGreenSeconds  seconds of green left when green, otherwise 0
 * @param remainingYellowSeconds seconds of yellow left when yellow, otherwise 0
 * @param expectedGreenInSeconds predicted seconds until this direction is green (0 when green)
 * @param transitioning          whether a clearance transition is in progress
 * @param queueLength            stopped vehicles waiting on this approach
 * @param approachingVehicles    moving vehicles still approaching the stop line
 * @param averageWaitTime        average waiting time of queued vehicles (seconds)
 * @param maxWaitTime            longest waiting time on this approach (seconds)
 * @param demandLevel            demand classification for this approach
 */
public record SignalStatus(
        Direction direction,
        TrafficPhase phase,
        SignalColor color,
        double remainingGreenSeconds,
        double remainingYellowSeconds,
        double expectedGreenInSeconds,
        boolean transitioning,
        int queueLength,
        int approachingVehicles,
        double averageWaitTime,
        double maxWaitTime,
        DemandLevel demandLevel
) {
    public SignalStatus {
        Objects.requireNonNull(direction, "Direction cannot be null");
        Objects.requireNonNull(phase, "Phase cannot be null");
        Objects.requireNonNull(color, "Color cannot be null");
        Objects.requireNonNull(demandLevel, "DemandLevel cannot be null");
        remainingGreenSeconds = Math.max(0.0, remainingGreenSeconds);
        remainingYellowSeconds = Math.max(0.0, remainingYellowSeconds);
        expectedGreenInSeconds = Math.max(0.0, expectedGreenInSeconds);
        queueLength = Math.max(0, queueLength);
        approachingVehicles = Math.max(0, approachingVehicles);
        averageWaitTime = Math.max(0.0, averageWaitTime);
        maxWaitTime = Math.max(0.0, maxWaitTime);
    }

    /**
     * True when the approach is displaying green.
     */
    public boolean isGreen() {
        return color == SignalColor.GREEN;
    }

    /**
     * True when the approach is displaying yellow.
     */
    public boolean isYellow() {
        return color == SignalColor.YELLOW;
    }

    /**
     * True when the approach is displaying red.
     */
    public boolean isRed() {
        return color == SignalColor.RED;
    }
}
