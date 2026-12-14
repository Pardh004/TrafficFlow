package com.trafficflow.analytics;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.controller.AdaptiveController;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.controller.SignalController;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.TrafficSnapshot;

import java.util.Objects;

/**
 * Runs a fair, headless comparison between the Fixed-Time and Adaptive signal
 * controllers under identical conditions.
 *
 * <p>Both runs share the exact same {@link SimulationConfig} — same scenario
 * arrival distribution, same random seed, same duration and time step — so the
 * only difference is the signal strategy. All reported values are the actual
 * simulation outcomes; nothing is fabricated.</p>
 *
 * <p>The results are simulation measurements for an educational model, not
 * real-world traffic measurements.</p>
 */
public final class PerformanceComparison {

    /** Default fixed-time green duration applied to each corridor. */
    public static final double DEFAULT_FIXED_GREEN = 30.0;

    private PerformanceComparison() {
    }

    /**
     * Metrics measured for a single controller run.
     */
    public record Result(
            String controllerName,
            double averageWaitingTime,
            double maximumWaitingTime,
            double averageQueueLength,
            int vehiclesProcessed,
            double throughputPerMinute,
            double simulationDurationSeconds
    ) {
        public Result {
            Objects.requireNonNull(controllerName, "Controller name cannot be null");
        }
    }

    /**
     * Full comparison report for a scenario and seed.
     */
    public record Report(
            String scenarioId,
            String scenarioName,
            long seed,
            double configuredDurationSeconds,
            Result fixedTime,
            Result adaptive
    ) {
        public Report {
            Objects.requireNonNull(fixedTime, "Fixed-time result cannot be null");
            Objects.requireNonNull(adaptive, "Adaptive result cannot be null");
        }

        public boolean adaptiveReducedAverageWait() {
            return adaptive.averageWaitingTime() < fixedTime.averageWaitingTime();
        }

        public boolean adaptiveProcessedMore() {
            return adaptive.vehiclesProcessed() > fixedTime.vehiclesProcessed();
        }
    }

    /**
     * Compares the two controllers for a scenario using an explicit seed, timing
     * profile, duration and time step.
     */
    public static Report compare(TrafficScenario scenario,
                                 long seed,
                                 SignalTimingConfig timing,
                                 double durationSeconds,
                                 double timeStep) {
        Objects.requireNonNull(scenario, "Scenario cannot be null");
        Objects.requireNonNull(timing, "Signal timing cannot be null");

        SimulationConfig config = SimulationConfig.builder()
                .duration(durationSeconds)
                .timeStep(timeStep)
                .arrivalRates(scenario.arrivalRates())
                .seed(seed)
                .signalTiming(timing)
                .build();

        return compare(scenario, config);
    }

    /**
     * Compares the two controllers using a template configuration. The scenario's
     * arrival rates replace the template rates; every other parameter (seed,
     * duration, time step, physical parameters, signal timing) is shared.
     */
    public static Report compare(TrafficScenario scenario, SimulationConfig template) {
        Objects.requireNonNull(scenario, "Scenario cannot be null");
        Objects.requireNonNull(template, "Template config cannot be null");

        SimulationConfig config = SimulationConfig.builder()
                .duration(template.getSimulationDuration())
                .timeStep(template.getTimeStep())
                .arrivalRates(scenario.arrivalRates())
                .seed(template.getRandomSeed())
                .cruisingSpeed(template.getCruisingSpeed())
                .minimumGap(template.getMinimumGap())
                .timeHeadway(template.getTimeHeadway())
                .maximumSpacing(template.getMaximumSpacing())
                .signalTiming(template.getSignalTiming())
                .build();

        SignalTimingConfig timing = config.getSignalTiming();
        FixedTimeController fixed = new FixedTimeController(
                DEFAULT_FIXED_GREEN, DEFAULT_FIXED_GREEN,
                timing.getYellowDuration(), timing.getAllRedDuration());
        AdaptiveController adaptive = new AdaptiveController(timing, 1.0, 0.5, 5.0);

        Result fixedResult = run(config, fixed);
        Result adaptiveResult = run(config, adaptive);

        return new Report(scenario.id(), scenario.displayName(), config.getRandomSeed(),
                config.getSimulationDuration(), fixedResult, adaptiveResult);
    }

    /**
     * Runs a single controller headlessly to completion and measures its outcome.
     */
    public static Result run(SimulationConfig config, SignalController controller) {
        Objects.requireNonNull(config, "Config cannot be null");
        Objects.requireNonNull(controller, "Controller cannot be null");

        SimulationEngine engine = new SimulationEngine(config, controller);
        engine.start();

        double dt = config.getTimeStep();
        int maxSteps = (int) Math.ceil(config.getSimulationDuration() / dt) + 10;
        int steps = 0;
        while (!engine.isCompleted() && steps < maxSteps) {
            engine.step();
            steps++;
        }

        TrafficSnapshot snapshot = engine.createTrafficSnapshot();
        GlobalMetrics global = snapshot.analytics().global();
        double elapsed = engine.getCurrentSimTime();
        double throughput = elapsed > 1e-9
                ? (global.totalVehiclesProcessed() / elapsed) * 60.0
                : 0.0;

        return new Result(
                controller.getName(),
                global.averageWaitingTime(),
                global.maximumWaitingTime(),
                global.averageQueueLength(),
                global.totalVehiclesProcessed(),
                throughput,
                elapsed);
    }
}
