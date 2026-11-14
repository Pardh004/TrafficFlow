package com.trafficflow.analytics;

/**
 * A single throughput observation sampled from the simulation.
 *
 * @param simulationTime     simulation time of the sample (seconds)
 * @param cumulativeProcessed cumulative vehicles processed at that time
 * @param vehiclesPerMinute  throughput observed in the interval since the previous sample
 */
public record ThroughputSample(
        double simulationTime,
        int cumulativeProcessed,
        double vehiclesPerMinute
) {
    public ThroughputSample {
        simulationTime = Math.max(0.0, simulationTime);
        cumulativeProcessed = Math.max(0, cumulativeProcessed);
        vehiclesPerMinute = Math.max(0.0, vehiclesPerMinute);
    }
}
