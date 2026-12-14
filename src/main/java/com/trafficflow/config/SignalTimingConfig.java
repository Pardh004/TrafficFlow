package com.trafficflow.config;

import java.util.Objects;

/**
 * Immutable, validated configuration of the signal timing and demand-allocation
 * parameters used by the adaptive signal controller.
 *
 * <p>All timing values are expressed in simulation seconds. Keeping them in a
 * dedicated configuration object removes magic numbers from the controller and
 * allows the same algorithm to be tuned without code changes.</p>
 */
public final class SignalTimingConfig {

    public static final double DEFAULT_MIN_GREEN = 10.0;
    public static final double DEFAULT_MAX_GREEN = 45.0;
    public static final double DEFAULT_YELLOW = 3.0;
    public static final double DEFAULT_ALL_RED = 1.0;
    public static final double DEFAULT_GREEN_EXTENSION = 2.0;
    public static final double DEFAULT_FAIRNESS_THRESHOLD = 30.0;

    private final double minGreenDuration;
    private final double maxGreenDuration;
    private final double yellowDuration;
    private final double allRedDuration;
    private final double greenExtensionInterval;
    private final double fairnessThreshold;

    public SignalTimingConfig(double minGreenDuration,
                              double maxGreenDuration,
                              double yellowDuration,
                              double allRedDuration,
                              double greenExtensionInterval,
                              double fairnessThreshold) {
        if (!Double.isFinite(minGreenDuration) || minGreenDuration <= 0.0) {
            throw new IllegalArgumentException("Minimum green duration must be positive and finite: " + minGreenDuration);
        }
        if (!Double.isFinite(maxGreenDuration) || maxGreenDuration < minGreenDuration) {
            throw new IllegalArgumentException("Maximum green duration cannot be less than minimum green duration");
        }
        if (!Double.isFinite(yellowDuration) || yellowDuration <= 0.0) {
            throw new IllegalArgumentException("Yellow duration must be positive and finite: " + yellowDuration);
        }
        if (!Double.isFinite(allRedDuration) || allRedDuration < 0.0) {
            throw new IllegalArgumentException("All-red duration cannot be negative or non-finite: " + allRedDuration);
        }
        if (!Double.isFinite(greenExtensionInterval) || greenExtensionInterval <= 0.0) {
            throw new IllegalArgumentException("Green extension interval must be positive and finite: " + greenExtensionInterval);
        }
        if (!Double.isFinite(fairnessThreshold) || fairnessThreshold <= 0.0) {
            throw new IllegalArgumentException("Fairness threshold must be positive and finite: " + fairnessThreshold);
        }

        this.minGreenDuration = minGreenDuration;
        this.maxGreenDuration = maxGreenDuration;
        this.yellowDuration = yellowDuration;
        this.allRedDuration = allRedDuration;
        this.greenExtensionInterval = greenExtensionInterval;
        this.fairnessThreshold = fairnessThreshold;
    }

    /**
     * Returns the recommended initial timing profile for the TrafficFlow simulation:
     * 10s minimum green, 45s maximum green, 3s yellow, 1s all-red, 2s extension, 30s fairness.
     */
    public static SignalTimingConfig defaults() {
        return new SignalTimingConfig(
                DEFAULT_MIN_GREEN,
                DEFAULT_MAX_GREEN,
                DEFAULT_YELLOW,
                DEFAULT_ALL_RED,
                DEFAULT_GREEN_EXTENSION,
                DEFAULT_FAIRNESS_THRESHOLD);
    }

    public double getMinGreenDuration() {
        return minGreenDuration;
    }

    public double getMaxGreenDuration() {
        return maxGreenDuration;
    }

    public double getYellowDuration() {
        return yellowDuration;
    }

    public double getAllRedDuration() {
        return allRedDuration;
    }

    public double getGreenExtensionInterval() {
        return greenExtensionInterval;
    }

    public double getFairnessThreshold() {
        return fairnessThreshold;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SignalTimingConfig other)) {
            return false;
        }
        return Double.compare(minGreenDuration, other.minGreenDuration) == 0
                && Double.compare(maxGreenDuration, other.maxGreenDuration) == 0
                && Double.compare(yellowDuration, other.yellowDuration) == 0
                && Double.compare(allRedDuration, other.allRedDuration) == 0
                && Double.compare(greenExtensionInterval, other.greenExtensionInterval) == 0
                && Double.compare(fairnessThreshold, other.fairnessThreshold) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(minGreenDuration, maxGreenDuration, yellowDuration,
                allRedDuration, greenExtensionInterval, fairnessThreshold);
    }

    @Override
    public String toString() {
        return "SignalTimingConfig{" +
                "minGreen=" + minGreenDuration +
                ", maxGreen=" + maxGreenDuration +
                ", yellow=" + yellowDuration +
                ", allRed=" + allRedDuration +
                ", extension=" + greenExtensionInterval +
                ", fairness=" + fairnessThreshold +
                '}';
    }

    public static final class Builder {
        private double minGreenDuration = DEFAULT_MIN_GREEN;
        private double maxGreenDuration = DEFAULT_MAX_GREEN;
        private double yellowDuration = DEFAULT_YELLOW;
        private double allRedDuration = DEFAULT_ALL_RED;
        private double greenExtensionInterval = DEFAULT_GREEN_EXTENSION;
        private double fairnessThreshold = DEFAULT_FAIRNESS_THRESHOLD;

        public Builder minGreenDuration(double value) {
            this.minGreenDuration = value;
            return this;
        }

        public Builder maxGreenDuration(double value) {
            this.maxGreenDuration = value;
            return this;
        }

        public Builder yellowDuration(double value) {
            this.yellowDuration = value;
            return this;
        }

        public Builder allRedDuration(double value) {
            this.allRedDuration = value;
            return this;
        }

        public Builder greenExtensionInterval(double value) {
            this.greenExtensionInterval = value;
            return this;
        }

        public Builder fairnessThreshold(double value) {
            this.fairnessThreshold = value;
            return this;
        }

        public SignalTimingConfig build() {
            return new SignalTimingConfig(minGreenDuration, maxGreenDuration,
                    yellowDuration, allRedDuration, greenExtensionInterval, fairnessThreshold);
        }
    }
}
