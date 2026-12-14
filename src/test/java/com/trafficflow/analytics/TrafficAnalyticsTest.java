package com.trafficflow.analytics;

import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.DemandLevel;
import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.model.Vehicle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TrafficAnalyticsTest {

    private SimulationEngine newEngine(long seed) {
        SimulationConfig config = ScenarioPreset.NORMAL_TRAFFIC.toConfig(seed);
        SimulationEngine engine = new SimulationEngine(config, new FixedTimeController());
        engine.start();
        return engine;
    }

    @Test
    @DisplayName("Global metrics are derived from actual simulation state")
    void globalMetricsMatchSimulation() {
        SimulationEngine engine = newEngine(11L);
        for (int i = 0; i < 300; i++) {
            engine.step();
        }

        TrafficSnapshot snapshot = engine.createTrafficSnapshot();
        GlobalMetrics global = snapshot.analytics().global();

        assertEquals(engine.getSpawner().getTotalVehiclesGenerated(), global.totalVehiclesGenerated());
        assertEquals(engine.getIntersection().getTotalActiveVehicles(), global.activeVehicles());
        assertEquals(engine.getIntersection().getTotalClearedVehicles(), global.totalVehiclesProcessed());
        assertEquals(engine.getIntersection().getTotalQueueLength(), global.totalVehiclesWaiting());
        assertEquals(engine.getAverageWaitTimeProcessed(), global.averageWaitingTime(), 1e-9);
        assertEquals(engine.getMaxWaitTimeProcessed(), global.maximumWaitingTime(), 1e-9);
        assertEquals(30.0, global.simulationElapsedSeconds(), 1e-9);
    }

    @Test
    @DisplayName("Per-direction metrics match live signal and queue state")
    void directionMetricsMatchState() {
        SimulationEngine engine = newEngine(22L);
        for (int i = 0; i < 150; i++) {
            engine.step();
        }

        TrafficSnapshot snapshot = engine.createTrafficSnapshot();
        Intersection intersection = engine.getIntersection();

        for (Direction dir : Direction.values()) {
            DirectionMetrics metrics = snapshot.analytics().direction(dir);
            assertNotNull(metrics, "Direction metrics must exist for " + dir);
            assertEquals(dir, metrics.direction());
            assertEquals(intersection.getQueueLength(dir), metrics.queueLength());
            assertEquals(intersection.getApproachingVehicleCount(dir), metrics.approachingVehicles());
            assertEquals(intersection.getAverageWaitTime(dir), metrics.averageWaitTime(), 1e-9);
            assertEquals(intersection.getMaxWaitTime(dir), metrics.maximumWaitTime(), 1e-9);
            assertEquals(intersection.getSignal(dir), metrics.signalColor());
            assertEquals(intersection.getApproach(dir).getClearedVehicleCount(), metrics.vehiclesProcessed());
            assertEquals(DemandLevel.classify(metrics.queueLength(), metrics.approachingVehicles(),
                    metrics.maximumWaitTime()), metrics.demandLevel());
        }
    }

    @Test
    @DisplayName("Throughput history accumulates on the sampling interval and reflects processed vehicles")
    void throughputHistoryAccumulates() {
        SimulationEngine engine = newEngine(33L);
        for (int i = 0; i < 400; i++) {
            engine.step();
            if (i % 5 == 0) {
                engine.createTrafficSnapshot();
            }
        }

        AnalyticsSnapshot analytics = engine.createTrafficSnapshot().analytics();
        assertFalse(analytics.throughputHistory().isEmpty(), "Throughput history must not be empty");

        ThroughputSample last = analytics.throughputHistory().get(analytics.throughputHistory().size() - 1);
        assertEquals(engine.getIntersection().getTotalClearedVehicles(), last.cumulativeProcessed());
        assertTrue(last.vehiclesPerMinute() >= 0.0);

        // Consecutive samples must be at least the configured sampling interval apart.
        for (int i = 1; i < analytics.throughputHistory().size(); i++) {
            double gap = analytics.throughputHistory().get(i).simulationTime()
                    - analytics.throughputHistory().get(i - 1).simulationTime();
            assertTrue(gap >= TrafficAnalytics.DEFAULT_SAMPLE_INTERVAL - 1e-9,
                    "Samples must respect the sampling interval, gap=" + gap);
        }
    }

    @Test
    @DisplayName("Idle simulation reports zero metrics (nothing is hard-coded)")
    void idleSimulationReportsZeros() {
        SimulationEngine engine = new SimulationEngine(
                SimulationConfig.builder().duration(60.0).build(), new FixedTimeController());

        TrafficSnapshot snapshot = engine.createTrafficSnapshot();
        GlobalMetrics global = snapshot.analytics().global();

        assertEquals(0, global.totalVehiclesGenerated());
        assertEquals(0, global.activeVehicles());
        assertEquals(0, global.totalVehiclesProcessed());
        assertEquals(0, global.totalVehiclesWaiting());
        assertEquals(0.0, global.averageWaitingTime(), 1e-9);
        assertEquals(0.0, global.maximumWaitingTime(), 1e-9);

        for (Direction dir : Direction.values()) {
            DirectionMetrics metrics = snapshot.analytics().direction(dir);
            assertEquals(0, metrics.queueLength());
            assertEquals(0, metrics.approachingVehicles());
            assertEquals(0, metrics.vehiclesProcessed());
        }
    }

    @Test
    @DisplayName("Demand classification reflects queued and approaching vehicles")
    void demandClassificationReflectsDemand() {
        TrafficAnalytics analytics = new TrafficAnalytics();
        Intersection intersection = new Intersection();

        for (int i = 0; i < 10; i++) {
            Vehicle v = new Vehicle(i + 1, Direction.NORTH, 0.0, 0.0, 4.5);
            v.setPosition(150.0 - i * 8.0);
            v.step(20.0);
            intersection.getApproach(Direction.NORTH).insertVehicle(v);
        }
        for (int i = 0; i < 4; i++) {
            Vehicle moving = new Vehicle(100 + i, Direction.NORTH, 0.0, 8.0, 4.5);
            moving.setPosition(40.0 + i * 10.0);
            intersection.getApproach(Direction.NORTH).insertVehicle(moving);
        }
        intersection.setPhase(com.trafficflow.model.TrafficPhase.NS_GREEN);

        AnalyticsSnapshot snapshot = analytics.snapshot(10.0, intersection, 14);
        DirectionMetrics north = snapshot.direction(Direction.NORTH);

        assertEquals(10, north.queueLength());
        assertEquals(4, north.approachingVehicles());
        assertEquals(14, north.totalDemandVehicles());
        assertEquals(SignalColor.GREEN, north.signalColor());
        assertEquals(DemandLevel.VERY_HIGH, north.demandLevel());
    }

    @Test
    @DisplayName("Analytics reset clears accumulated throughput and metrics")
    void resetClearsAnalytics() {
        SimulationEngine engine = newEngine(44L);
        for (int i = 0; i < 200; i++) {
            engine.step();
            if (i % 5 == 0) {
                engine.createTrafficSnapshot();
            }
        }
        assertFalse(engine.createTrafficSnapshot().analytics().throughputHistory().isEmpty());

        engine.reset();

        TrafficSnapshot snapshot = engine.createTrafficSnapshot();
        assertEquals(0, snapshot.analytics().global().totalVehiclesProcessed());
        assertEquals(0, snapshot.analytics().global().totalVehiclesWaiting());
        for (Direction dir : Direction.values()) {
            assertEquals(0, snapshot.analytics().direction(dir).queueLength());
        }
    }

    @Test
    @DisplayName("Analytics snapshot collections are immutable")
    void analyticsCollectionsImmutable() {
        TrafficAnalytics analytics = new TrafficAnalytics();
        AnalyticsSnapshot snapshot = analytics.snapshot(0.0, new Intersection(), 0);

        assertThrows(UnsupportedOperationException.class, () -> snapshot.directions().clear());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.throughputHistory().clear());
    }
}
