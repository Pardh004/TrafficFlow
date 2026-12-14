package com.trafficflow.service;

import com.trafficflow.model.Direction;
import com.trafficflow.model.TrafficPhase;

import java.util.Objects;

/**
 * Immutable record of a manual green request and its lifecycle.
 *
 * <p>Each lifecycle transition (queued, applied, completed, rejected, cancelled)
 * is recorded as a separate history entry with the same {@code id}.</p>
 *
 * @param id                    monotonic request identifier
 * @param direction             requested approach direction
 * @param targetPhase           corridor green phase that serves the direction
 * @param requestedDuration     requested green duration in seconds (clamped to safe limits)
 * @param requestedAtSimTime    simulation time at which the request was made
 * @param status                lifecycle status
 * @param resolvedAtSimTime     simulation time the status was reached
 * @param detail                human-readable explanation
 */
public record ManualRequest(
        long id,
        Direction direction,
        TrafficPhase targetPhase,
        double requestedDuration,
        double requestedAtSimTime,
        Status status,
        double resolvedAtSimTime,
        String detail
) {
    public enum Status {
        QUEUED,
        APPLIED,
        COMPLETED,
        REJECTED,
        CANCELLED
    }

    public ManualRequest {
        Objects.requireNonNull(direction, "Direction cannot be null");
        Objects.requireNonNull(targetPhase, "Target phase cannot be null");
        Objects.requireNonNull(status, "Status cannot be null");
        detail = (detail == null) ? "" : detail;
        requestedDuration = Math.max(0.0, requestedDuration);
    }

    /**
     * Returns a copy of this request with a new lifecycle status.
     */
    public ManualRequest withStatus(Status newStatus, double resolvedAt, String newDetail) {
        return new ManualRequest(id, direction, targetPhase, requestedDuration,
                requestedAtSimTime, newStatus, resolvedAt, newDetail);
    }
}
