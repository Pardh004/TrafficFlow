package com.trafficflow.analytics;

import com.trafficflow.model.Direction;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable analytics payload for one tick, containing global metrics,
 * per-direction metrics and a rolling throughput history.
 */
public record AnalyticsSnapshot(
        GlobalMetrics global,
        Map<Direction, DirectionMetrics> directions,
        List<ThroughputSample> throughputHistory
) {
    public AnalyticsSnapshot {
        Objects.requireNonNull(global, "Global metrics cannot be null");
        Objects.requireNonNull(directions, "Direction metrics cannot be null");
        Objects.requireNonNull(throughputHistory, "Throughput history cannot be null");

        Map<Direction, DirectionMetrics> copy = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            DirectionMetrics metrics = directions.get(dir);
            if (metrics != null) {
                copy.put(dir, metrics);
            }
        }
        directions = Collections.unmodifiableMap(copy);
        throughputHistory = List.copyOf(throughputHistory);
    }

    public DirectionMetrics direction(Direction direction) {
        return directions.get(direction);
    }

    public static AnalyticsSnapshot empty() {
        return new AnalyticsSnapshot(GlobalMetrics.empty(), new EnumMap<>(Direction.class), List.of());
    }
}
