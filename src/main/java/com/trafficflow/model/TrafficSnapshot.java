package com.trafficflow.model;

import com.trafficflow.analytics.AnalyticsSnapshot;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable, engine-produced view of the complete traffic system for one tick.
 *
 * <p>It augments the raw {@link SimulationSnapshot} with per-direction
 * {@link SignalStatus} countdowns and the active operating mode. The JavaFX layer
 * consumes this object only; it never reads mutable simulation internals directly.</p>
 */
public final class TrafficSnapshot {

    private final SimulationSnapshot simulation;
    private final Map<Direction, SignalStatus> signalStatuses;
    private final String operatingMode;
    private final EmergencyStatus emergencyStatus;
    private final AnalyticsSnapshot analytics;

    private TrafficSnapshot(SimulationSnapshot simulation,
                            Map<Direction, SignalStatus> signalStatuses,
                            String operatingMode,
                            EmergencyStatus emergencyStatus,
                            AnalyticsSnapshot analytics) {
        this.simulation = Objects.requireNonNull(simulation, "SimulationSnapshot cannot be null");
        Objects.requireNonNull(signalStatuses, "Signal statuses cannot be null");
        Map<Direction, SignalStatus> copy = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            SignalStatus status = signalStatuses.get(dir);
            if (status != null) {
                copy.put(dir, status);
            }
        }
        this.signalStatuses = Collections.unmodifiableMap(copy);
        this.operatingMode = Objects.requireNonNull(operatingMode, "Operating mode cannot be null");
        this.emergencyStatus = Objects.requireNonNull(emergencyStatus, "Emergency status cannot be null");
        this.analytics = Objects.requireNonNull(analytics, "Analytics cannot be null");
    }

    public SimulationSnapshot simulation() {
        return simulation;
    }

    public Map<Direction, SignalStatus> signalStatuses() {
        return signalStatuses;
    }

    public SignalStatus signalStatus(Direction direction) {
        return signalStatuses.get(direction);
    }

    public String operatingMode() {
        return operatingMode;
    }

    public EmergencyStatus emergencyStatus() {
        return emergencyStatus;
    }

    public boolean isEmergencyActive() {
        return emergencyStatus.active();
    }

    public AnalyticsSnapshot analytics() {
        return analytics;
    }

    public double simulationTime() {
        return simulation.simulationTime();
    }

    public boolean isCompleted() {
        return simulation.isCompleted();
    }

    public boolean isPaused() {
        return simulation.isPaused();
    }

    public static Builder builder(SimulationSnapshot simulation) {
        return new Builder(simulation);
    }

    public static final class Builder {
        private final SimulationSnapshot simulation;
        private final Map<Direction, SignalStatus> signalStatuses = new EnumMap<>(Direction.class);
        private String operatingMode = "Adaptive";
        private EmergencyStatus emergencyStatus = EmergencyStatus.inactive();
        private AnalyticsSnapshot analytics = AnalyticsSnapshot.empty();

        private Builder(SimulationSnapshot simulation) {
            this.simulation = Objects.requireNonNull(simulation, "SimulationSnapshot cannot be null");
        }

        public Builder signalStatus(Direction direction, SignalStatus status) {
            signalStatuses.put(Objects.requireNonNull(direction), Objects.requireNonNull(status));
            return this;
        }

        public Builder signalStatuses(Map<Direction, SignalStatus> statuses) {
            signalStatuses.putAll(Objects.requireNonNull(statuses));
            return this;
        }

        public Builder operatingMode(String operatingMode) {
            this.operatingMode = Objects.requireNonNull(operatingMode);
            return this;
        }

        public Builder emergencyStatus(EmergencyStatus emergencyStatus) {
            this.emergencyStatus = Objects.requireNonNull(emergencyStatus);
            return this;
        }

        public Builder analytics(AnalyticsSnapshot analytics) {
            this.analytics = Objects.requireNonNull(analytics);
            return this;
        }

        public TrafficSnapshot build() {
            return new TrafficSnapshot(simulation, signalStatuses, operatingMode, emergencyStatus, analytics);
        }
    }
}
