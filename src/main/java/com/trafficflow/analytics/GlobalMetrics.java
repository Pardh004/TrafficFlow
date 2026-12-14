package com.trafficflow.analytics;

/**
 * Immutable global traffic metrics for the whole intersection.
 *
 * @param totalVehiclesGenerated total vehicles created by the spawner
 * @param activeVehicles         vehicles currently active on any approach
 * @param totalVehiclesProcessed cumulative vehicles cleared
 * @param totalVehiclesWaiting   vehicles currently queued across all approaches
 * @param averageWaitingTime     average waiting time of processed vehicles (seconds)
 * @param maximumWaitingTime     maximum waiting time experienced by a processed vehicle (seconds)
 * @param averageQueueLength     time-averaged total queue length across all approaches
 * @param vehiclesPerMinute      recent observed throughput (vehicles per minute)
 * @param simulationElapsedSeconds elapsed simulation time
 */
public record GlobalMetrics(
        int totalVehiclesGenerated,
        int activeVehicles,
        int totalVehiclesProcessed,
        int totalVehiclesWaiting,
        double averageWaitingTime,
        double maximumWaitingTime,
        double averageQueueLength,
        double vehiclesPerMinute,
        double simulationElapsedSeconds
) {
    public GlobalMetrics {
        totalVehiclesGenerated = Math.max(0, totalVehiclesGenerated);
        activeVehicles = Math.max(0, activeVehicles);
        totalVehiclesProcessed = Math.max(0, totalVehiclesProcessed);
        totalVehiclesWaiting = Math.max(0, totalVehiclesWaiting);
        averageWaitingTime = Math.max(0.0, averageWaitingTime);
        maximumWaitingTime = Math.max(0.0, maximumWaitingTime);
        averageQueueLength = Math.max(0.0, averageQueueLength);
        vehiclesPerMinute = Math.max(0.0, vehiclesPerMinute);
        simulationElapsedSeconds = Math.max(0.0, simulationElapsedSeconds);
    }

    public static GlobalMetrics empty() {
        return new GlobalMetrics(0, 0, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0);
    }
}
