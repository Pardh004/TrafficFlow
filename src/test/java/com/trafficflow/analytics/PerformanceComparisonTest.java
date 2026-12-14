package com.trafficflow.analytics;

import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.engine.SimulationEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PerformanceComparisonTest {

    private SimulationConfig template(long seed, ScenarioPreset preset) {
        return SimulationConfig.builder()
                .duration(60.0)
                .timeStep(0.1)
                .arrivalRates(preset.getArrivalRates())
                .seed(seed)
                .signalTiming(SignalTimingConfig.defaults())
                .build();
    }

    @Test
    @DisplayName("Both controllers run under identical configuration, seed and duration")
    void identicalConditions() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.NORMAL_TRAFFIC);
        SimulationConfig config = template(101L, ScenarioPreset.NORMAL_TRAFFIC);

        PerformanceComparison.Report report = PerformanceComparison.compare(scenario, config);

        assertEquals(60.0, report.configuredDurationSeconds(), 1e-9);
        assertEquals(60.0, report.fixedTime().simulationDurationSeconds(), 1e-9);
        assertEquals(60.0, report.adaptive().simulationDurationSeconds(), 1e-9);
        assertEquals(101L, report.seed());
        assertEquals(scenario.id(), report.scenarioId());
        assertNotEquals(report.fixedTime().controllerName(), report.adaptive().controllerName());
    }

    @Test
    @DisplayName("Comparison is deterministic for identical seed and scenario")
    void deterministicComparison() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.RUSH_HOUR);

        PerformanceComparison.Report first = PerformanceComparison.compare(
                scenario, 2025L, SignalTimingConfig.defaults(), 60.0, 0.1);
        PerformanceComparison.Report second = PerformanceComparison.compare(
                scenario, 2025L, SignalTimingConfig.defaults(), 60.0, 0.1);

        assertEquals(first.fixedTime(), second.fixedTime(),
                "Fixed-time results must be reproducible for the same seed");
        assertEquals(first.adaptive(), second.adaptive(),
                "Adaptive results must be reproducible for the same seed");
    }

    @Test
    @DisplayName("Reported metrics are actual simulation outcomes, not fabricated")
    void resultsAreActualOutcomes() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.NORMAL_TRAFFIC);
        SimulationConfig config = template(77L, ScenarioPreset.NORMAL_TRAFFIC);

        PerformanceComparison.Report report = PerformanceComparison.compare(scenario, config);

        // Independently run the same fixed-time simulation and compare the result.
        SignalTimingConfig timing = config.getSignalTiming();
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController(
                PerformanceComparison.DEFAULT_FIXED_GREEN, PerformanceComparison.DEFAULT_FIXED_GREEN,
                timing.getYellowDuration(), timing.getAllRedDuration()));
        engine.start();
        int guard = 0;
        while (!engine.isCompleted() && guard++ < 1000) {
            engine.step();
        }

        assertEquals(engine.getIntersection().getTotalClearedVehicles(),
                report.fixedTime().vehiclesProcessed(),
                "Comparison must report the real processed vehicle count");
        assertTrue(report.fixedTime().throughputPerMinute() > 0.0);
        assertTrue(report.fixedTime().vehiclesProcessed() > 0);
    }

    @Test
    @DisplayName("Both controllers are measured even under high demand")
    void highDemandComparison() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.RUSH_HOUR);
        PerformanceComparison.Report report = PerformanceComparison.compare(
                scenario, 9L, SignalTimingConfig.defaults(), 60.0, 0.1);

        assertTrue(report.fixedTime().vehiclesProcessed() > 0);
        assertTrue(report.adaptive().vehiclesProcessed() > 0);
        assertTrue(report.fixedTime().averageQueueLength() >= 0.0);
        assertTrue(report.adaptive().averageQueueLength() >= 0.0);
        assertTrue(report.fixedTime().maximumWaitingTime() >= report.fixedTime().averageWaitingTime() - 1e-9);
        assertTrue(report.adaptive().maximumWaitingTime() >= report.adaptive().averageWaitingTime() - 1e-9);
    }

    @Test
    @DisplayName("Report helper comparisons agree with the measured values")
    void reportHelpers() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.NORTH_SOUTH_HEAVY);
        PerformanceComparison.Report report = PerformanceComparison.compare(
                scenario, 3L, SignalTimingConfig.defaults(), 60.0, 0.1);

        assertEquals(report.adaptive().averageWaitingTime() < report.fixedTime().averageWaitingTime(),
                report.adaptiveReducedAverageWait());
        assertEquals(report.adaptive().vehiclesProcessed() > report.fixedTime().vehiclesProcessed(),
                report.adaptiveProcessedMore());
    }

    @Test
    @DisplayName("Low-demand comparison reports metric values within physical bounds")
    void lowDemandComparisonBounds() {
        TrafficScenario scenario = TrafficScenario.fromPreset(ScenarioPreset.NORMAL_TRAFFIC);
        PerformanceComparison.Report report = PerformanceComparison.compare(
                scenario, 55L, SignalTimingConfig.defaults(), 30.0, 0.1);

        assertTrue(report.fixedTime().averageWaitingTime() >= 0.0);
        assertTrue(report.adaptive().averageWaitingTime() >= 0.0);
        assertTrue(report.fixedTime().throughputPerMinute() >= 0.0);
        assertTrue(report.adaptive().throughputPerMinute() >= 0.0);
    }
}
