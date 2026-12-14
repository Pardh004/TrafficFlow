package com.trafficflow.analytics;

import com.trafficflow.model.DemandLevel;
import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.Vehicle;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Computes traffic analytics from live simulation state.
 *
 * <p>Global aggregates and the throughput history are sampled on a fixed
 * simulation-time interval rather than every render frame, keeping the JavaFX
 * rendering loop cheap. Per-direction metrics are cheap to compute and are read
 * live so the dashboard always reflects the current queue and signal state.</p>
 *
 * <p>All values are derived from actual simulation data; none are hard-coded.</p>
 */
public class TrafficAnalytics {

    public static final double DEFAULT_SAMPLE_INTERVAL = 0.5;
    private static final int MAX_THROUGHPUT_SAMPLES = 240;

    private final double sampleInterval;
    private final List<ThroughputSample> throughput = new ArrayList<>();

    private double lastSampleTime = Double.NaN;
    private int lastProcessed = 0;
    private double queueSum = 0.0;
    private int queueSamples = 0;
    private double recentThroughput = 0.0;
    private GlobalMetrics cachedGlobal = GlobalMetrics.empty();

    public TrafficAnalytics() {
        this(DEFAULT_SAMPLE_INTERVAL);
    }

    public TrafficAnalytics(double sampleInterval) {
        if (!Double.isFinite(sampleInterval) || sampleInterval <= 0.0) {
            throw new IllegalArgumentException("Sample interval must be positive and finite");
        }
        this.sampleInterval = sampleInterval;
    }

    /**
     * Resets all accumulated analytics state.
     */
    public void reset() {
        throughput.clear();
        lastSampleTime = Double.NaN;
        lastProcessed = 0;
        queueSum = 0.0;
        queueSamples = 0;
        recentThroughput = 0.0;
        cachedGlobal = GlobalMetrics.empty();
    }

    /**
     * Produces an immutable analytics snapshot for the current simulation state.
     * Sampling is throttled to {@link #sampleInterval} simulation seconds.
     *
     * @param simTime       current simulation time
     * @param intersection  current intersection state
     * @param totalGenerated total vehicles generated so far
     * @return immutable analytics snapshot
     */
    public AnalyticsSnapshot snapshot(double simTime, Intersection intersection, int totalGenerated) {
        Objects.requireNonNull(intersection, "Intersection cannot be null");
        sampleIfDue(simTime, intersection, totalGenerated);
        Map<Direction, DirectionMetrics> directions = computeDirections(intersection);
        return new AnalyticsSnapshot(cachedGlobal, directions, throughput);
    }

    private void sampleIfDue(double simTime, Intersection intersection, int totalGenerated) {
        if (!Double.isNaN(lastSampleTime) && simTime - lastSampleTime < sampleInterval - 1e-9) {
            return;
        }

        int processed = intersection.getTotalClearedVehicles();
        int totalQueue = intersection.getTotalQueueLength();
        queueSum += totalQueue;
        queueSamples++;

        double sumWait = 0.0;
        double maxWait = 0.0;
        for (Vehicle v : intersection.getAllClearedVehicles()) {
            double wait = v.getWaitTime();
            sumWait += wait;
            if (wait > maxWait) {
                maxWait = wait;
            }
        }
        double averageWait = (processed == 0) ? 0.0 : sumWait / processed;

        if (Double.isNaN(lastSampleTime)) {
            recentThroughput = 0.0;
        } else {
            double windowSeconds = simTime - lastSampleTime;
            int deltaProcessed = Math.max(0, processed - lastProcessed);
            recentThroughput = windowSeconds > 1e-9
                    ? (deltaProcessed / windowSeconds) * 60.0
                    : 0.0;
        }

        throughput.add(new ThroughputSample(simTime, processed, recentThroughput));
        if (throughput.size() > MAX_THROUGHPUT_SAMPLES) {
            throughput.remove(0);
        }

        double averageQueue = (queueSamples == 0) ? 0.0 : queueSum / queueSamples;
        cachedGlobal = new GlobalMetrics(
                totalGenerated,
                intersection.getTotalActiveVehicles(),
                processed,
                totalQueue,
                averageWait,
                maxWait,
                averageQueue,
                recentThroughput,
                simTime);

        lastSampleTime = simTime;
        lastProcessed = processed;
    }

    private Map<Direction, DirectionMetrics> computeDirections(Intersection intersection) {
        Map<Direction, DirectionMetrics> metrics = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            var lane = intersection.getApproach(dir);
            int queue = lane.getQueueLength();
            int approaching = lane.getApproachingVehicleCount();
            double averageWait = lane.getAverageWaitTime();
            double maxWait = lane.getMaxWaitTime();
            SignalColor color = intersection.getSignal(dir);
            DemandLevel level = DemandLevel.classify(queue, approaching, maxWait);
            metrics.put(dir, new DirectionMetrics(
                    dir,
                    queue,
                    approaching,
                    averageWait,
                    maxWait,
                    color,
                    level,
                    lane.getClearedVehicleCount()));
        }
        return metrics;
    }

    public List<ThroughputSample> getThroughputHistory() {
        return List.copyOf(throughput);
    }

    public double getSampleInterval() {
        return sampleInterval;
    }
}
