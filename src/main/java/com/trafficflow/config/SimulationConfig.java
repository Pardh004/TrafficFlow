package com.trafficflow.config;

import com.trafficflow.model.Direction;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable configuration parameters for a traffic simulation run.
 * Ensures all timing, arrival rates, physical boundaries, and random seeds are validated.
 */
public class SimulationConfig {

    public static final double DEFAULT_DURATION = 300.0;       // 5 minutes in simulation seconds
    public static final double DEFAULT_TIME_STEP = 0.1;         // 100 milliseconds internal physics step
    public static final double DEFAULT_CRUISING_SPEED = 10.0;   // 10.0 m/s = 36 km/h
    public static final double DEFAULT_MINIMUM_GAP = 3.0;       // 3.0 meters absolute bumper buffer
    public static final double DEFAULT_TIME_HEADWAY = 0.8;      // 0.8 seconds desired following headway
    public static final double DEFAULT_MAXIMUM_SPACING = 10.0;  // 10.0 meters preferred spacing ceiling
    public static final double DEFAULT_SAFE_GAP = DEFAULT_MINIMUM_GAP;
    public static final long DEFAULT_SEED = 42L;

    private final double simulationDuration;
    private final double timeStep;
    private final Map<Direction, Double> arrivalRates; // In vehicles per minute per direction
    private final long randomSeed;
    private final double cruisingSpeed;
    private final double minimumGap;
    private final double timeHeadway;
    private final double maximumSpacing;
    private final SignalTimingConfig signalTiming;

    public SimulationConfig(double simulationDuration,
                            double timeStep,
                            Map<Direction, Double> arrivalRates,
                            long randomSeed,
                            double cruisingSpeed,
                            double minimumGap) {
        this(simulationDuration, timeStep, arrivalRates, randomSeed, cruisingSpeed,
                minimumGap, DEFAULT_TIME_HEADWAY, DEFAULT_MAXIMUM_SPACING);
    }

    public SimulationConfig(double simulationDuration,
                            double timeStep,
                            Map<Direction, Double> arrivalRates,
                            long randomSeed,
                            double cruisingSpeed,
                            double minimumGap,
                            double timeHeadway,
                            double maximumSpacing) {
        this(simulationDuration, timeStep, arrivalRates, randomSeed, cruisingSpeed,
                minimumGap, timeHeadway, maximumSpacing, SignalTimingConfig.defaults());
    }

    public SimulationConfig(double simulationDuration,
                            double timeStep,
                            Map<Direction, Double> arrivalRates,
                            long randomSeed,
                            double cruisingSpeed,
                            double minimumGap,
                            double timeHeadway,
                            double maximumSpacing,
                            SignalTimingConfig signalTiming) {
        if (!Double.isFinite(simulationDuration) || simulationDuration <= 0.0) {
            throw new IllegalArgumentException("Simulation duration must be positive and finite: " + simulationDuration);
        }
        if (!Double.isFinite(timeStep) || timeStep <= 0.0) {
            throw new IllegalArgumentException("Time step must be positive and finite: " + timeStep);
        }
        if (timeStep > simulationDuration) {
            throw new IllegalArgumentException("Time step (" + timeStep + ") cannot exceed simulation duration (" + simulationDuration + ")");
        }
        if (!Double.isFinite(cruisingSpeed) || cruisingSpeed <= 0.0) {
            throw new IllegalArgumentException("Cruising speed must be positive and finite: " + cruisingSpeed);
        }
        if (!Double.isFinite(minimumGap) || minimumGap < 0.0) {
            throw new IllegalArgumentException("Minimum gap cannot be negative or non-finite: " + minimumGap);
        }
        if (!Double.isFinite(timeHeadway) || timeHeadway < 0.0) {
            throw new IllegalArgumentException("Time headway cannot be negative or non-finite: " + timeHeadway);
        }
        if (!Double.isFinite(maximumSpacing) || maximumSpacing <= 0.0) {
            throw new IllegalArgumentException("Maximum spacing must be positive and finite: " + maximumSpacing);
        }

        Objects.requireNonNull(arrivalRates, "Arrival rates map cannot be null");
        Map<Direction, Double> rates = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            Double rate = arrivalRates.get(dir);
            if (rate == null) {
                throw new IllegalArgumentException("Missing arrival rate for direction: " + dir);
            }
            if (!Double.isFinite(rate) || rate < 0.0) {
                throw new IllegalArgumentException("Arrival rate for " + dir + " must be non-negative and finite: " + rate);
            }
            rates.put(dir, rate);
        }

        this.simulationDuration = simulationDuration;
        this.timeStep = timeStep;
        this.arrivalRates = Collections.unmodifiableMap(rates);
        this.randomSeed = randomSeed;
        this.cruisingSpeed = cruisingSpeed;
        this.minimumGap = minimumGap;
        this.timeHeadway = timeHeadway;
        this.maximumSpacing = maximumSpacing;
        this.signalTiming = Objects.requireNonNull(signalTiming, "SignalTimingConfig cannot be null");
    }

    /**
     * Helper constructor with uniform arrival rate on all directions.
     */
    public SimulationConfig(double simulationDuration, double timeStep, double uniformRatePerMinute, long randomSeed) {
        this(simulationDuration, timeStep, createUniformRates(uniformRatePerMinute), randomSeed,
                DEFAULT_CRUISING_SPEED, DEFAULT_MINIMUM_GAP, DEFAULT_TIME_HEADWAY, DEFAULT_MAXIMUM_SPACING);
    }

    /**
     * Default configuration.
     */
    public SimulationConfig() {
        this(DEFAULT_DURATION, DEFAULT_TIME_STEP, createUniformRates(12.0), DEFAULT_SEED,
                DEFAULT_CRUISING_SPEED, DEFAULT_MINIMUM_GAP, DEFAULT_TIME_HEADWAY, DEFAULT_MAXIMUM_SPACING);
    }

    public static Map<Direction, Double> createUniformRates(double ratePerMinute) {
        Map<Direction, Double> rates = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            rates.put(dir, ratePerMinute);
        }
        return rates;
    }

    public double getSimulationDuration() {
        return simulationDuration;
    }

    public double getTimeStep() {
        return timeStep;
    }

    public Map<Direction, Double> getArrivalRates() {
        return arrivalRates;
    }

    public double getArrivalRate(Direction direction) {
        return arrivalRates.get(direction);
    }

    public long getRandomSeed() {
        return randomSeed;
    }

    public double getCruisingSpeed() {
        return cruisingSpeed;
    }

    public double getSafeGap() {
        return minimumGap;
    }

    public double getMinimumGap() {
        return minimumGap;
    }

    public double getTimeHeadway() {
        return timeHeadway;
    }

    public double getMaximumSpacing() {
        return maximumSpacing;
    }

    public SignalTimingConfig getSignalTiming() {
        return signalTiming;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private double duration = DEFAULT_DURATION;
        private double timeStep = DEFAULT_TIME_STEP;
        private final Map<Direction, Double> arrivalRates = new EnumMap<>(Direction.class);
        private long seed = DEFAULT_SEED;
        private double cruisingSpeed = DEFAULT_CRUISING_SPEED;
        private double minimumGap = DEFAULT_MINIMUM_GAP;
        private double timeHeadway = DEFAULT_TIME_HEADWAY;
        private double maximumSpacing = DEFAULT_MAXIMUM_SPACING;
        private SignalTimingConfig signalTiming = SignalTimingConfig.defaults();

        public Builder() {
            for (Direction dir : Direction.values()) {
                arrivalRates.put(dir, 12.0); // Default 12 veh/min
            }
        }

        public Builder duration(double duration) {
            this.duration = duration;
            return this;
        }

        public Builder timeStep(double timeStep) {
            this.timeStep = timeStep;
            return this;
        }

        public Builder arrivalRate(Direction direction, double ratePerMinute) {
            this.arrivalRates.put(Objects.requireNonNull(direction), ratePerMinute);
            return this;
        }

        public Builder arrivalRates(Map<Direction, Double> rates) {
            this.arrivalRates.putAll(Objects.requireNonNull(rates));
            return this;
        }

        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        public Builder cruisingSpeed(double cruisingSpeed) {
            this.cruisingSpeed = cruisingSpeed;
            return this;
        }

        public Builder safeGap(double minimumGap) {
            this.minimumGap = minimumGap;
            return this;
        }

        public Builder minimumGap(double minimumGap) {
            this.minimumGap = minimumGap;
            return this;
        }

        public Builder timeHeadway(double timeHeadway) {
            this.timeHeadway = timeHeadway;
            return this;
        }

        public Builder maximumSpacing(double maximumSpacing) {
            this.maximumSpacing = maximumSpacing;
            return this;
        }

        public Builder signalTiming(SignalTimingConfig signalTiming) {
            this.signalTiming = signalTiming;
            return this;
        }

        public SimulationConfig build() {
            return new SimulationConfig(duration, timeStep, arrivalRates, seed, cruisingSpeed,
                    minimumGap, timeHeadway, maximumSpacing, signalTiming);
        }
    }
}
