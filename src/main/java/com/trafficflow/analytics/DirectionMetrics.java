package com.trafficflow.analytics;

import com.trafficflow.model.DemandLevel;
import com.trafficflow.model.Direction;
import com.trafficflow.model.SignalColor;

import java.util.Objects;

/**
 * Immutable per-direction traffic metrics computed from live simulation state.
 *
 * @param direction          approach direction
 * @param queueLength        stopped vehicles waiting at/upstream of the stop line
 * @param approachingVehicles moving vehicles still approaching the stop line
 * @param averageWaitTime    average waiting time of queued vehicles (seconds)
 * @param maximumWaitTime    longest waiting time on the approach (seconds)
 * @param signalColor        current signal colour
 * @param demandLevel        demand classification
 * @param vehiclesProcessed  vehicles that have cleared this approach
 */
public record DirectionMetrics(
        Direction direction,
        int queueLength,
        int approachingVehicles,
        double averageWaitTime,
        double maximumWaitTime,
        SignalColor signalColor,
        DemandLevel demandLevel,
        int vehiclesProcessed
) {
    public DirectionMetrics {
        Objects.requireNonNull(direction, "Direction cannot be null");
        Objects.requireNonNull(signalColor, "Signal color cannot be null");
        Objects.requireNonNull(demandLevel, "Demand level cannot be null");
        queueLength = Math.max(0, queueLength);
        approachingVehicles = Math.max(0, approachingVehicles);
        averageWaitTime = Math.max(0.0, averageWaitTime);
        maximumWaitTime = Math.max(0.0, maximumWaitTime);
        vehiclesProcessed = Math.max(0, vehiclesProcessed);
    }

    /**
     * Total upstream demand (queued plus approaching vehicles).
     */
    public int totalDemandVehicles() {
        return queueLength + approachingVehicles;
    }
}
