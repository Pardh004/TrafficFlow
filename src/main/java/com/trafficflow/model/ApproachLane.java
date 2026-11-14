package com.trafficflow.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Manages vehicles traveling along a single approach toward the intersection.
 * Enforces:
 *  - Stop-line adherence based on signal state (RED / YELLOW / GREEN).
 *  - Safe bumper-to-bumper vehicle spacing (anti-collision).
 *  - Consistent, transparent kinematics without unnecessary physics complexity.
 *  - Queue and waiting time tracking for adaptive traffic scheduling.
 */
public class ApproachLane {

    public static final double DEFAULT_LANE_LENGTH = 200.0;
    public static final double DEFAULT_STOP_LINE_POSITION = 150.0;
    public static final double DEFAULT_MINIMUM_GAP = 3.0;
    public static final double DEFAULT_TIME_HEADWAY = 0.8;
    public static final double DEFAULT_MAXIMUM_SPACING = 10.0;
    public static final double DEFAULT_CRUISING_SPEED = 10.0;

    private final Direction direction;
    private final double laneLength;            // Total length in meters (e.g., 200m)
    private final double stopLinePosition;      // Stop line distance from entrance (e.g., 150m)
    private final double minimumGap;            // Minimum bumper-to-bumper buffer (e.g., 3.0m)
    private final double timeHeadway;           // Desired following time headway in seconds (e.g., 0.8s)
    private final double maximumSpacing;        // Preferred upper bound on following gap (e.g., 10m)
    private final double defaultCruisingSpeed;  // Standard speed in m/s (e.g., 10.0 m/s = 36 km/h)

    // Vehicles ordered from front (closest to/beyond stop line) to back (nearest to spawn)
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Vehicle> clearedVehicles = new ArrayList<>();

    /**
     * Constructs an approach lane with full car-following parameters and custom geometry.
     *
     * @param direction            compass direction of approach
     * @param laneLength           total road length in meters
     * @param stopLinePosition     distance from start to the stop line in meters
     * @param minimumGap           absolute minimum bumper-to-bumper gap in meters
     * @param timeHeadway          desired following time headway in seconds
     * @param maximumSpacing       preferred upper bound on the following gap in meters
     * @param defaultCruisingSpeed standard travel speed in m/s
     */
    public ApproachLane(Direction direction,
                        double laneLength,
                        double stopLinePosition,
                        double minimumGap,
                        double timeHeadway,
                        double maximumSpacing,
                        double defaultCruisingSpeed) {
        if (!Double.isFinite(laneLength) || laneLength <= 0) {
            throw new IllegalArgumentException("Lane length must be positive and finite");
        }
        if (!Double.isFinite(stopLinePosition) || stopLinePosition <= 0 || stopLinePosition >= laneLength) {
            throw new IllegalArgumentException("Stop line must be strictly between 0 and laneLength");
        }
        if (!Double.isFinite(minimumGap) || minimumGap < 0) {
            throw new IllegalArgumentException("Minimum gap cannot be negative");
        }
        if (!Double.isFinite(timeHeadway) || timeHeadway < 0) {
            throw new IllegalArgumentException("Time headway cannot be negative");
        }
        if (!Double.isFinite(maximumSpacing) || maximumSpacing <= 0) {
            throw new IllegalArgumentException("Maximum spacing must be positive and finite");
        }
        if (!Double.isFinite(defaultCruisingSpeed) || defaultCruisingSpeed <= 0) {
            throw new IllegalArgumentException("Cruising speed must be positive");
        }
        this.direction = Objects.requireNonNull(direction, "Direction cannot be null");
        this.laneLength = laneLength;
        this.stopLinePosition = stopLinePosition;
        this.minimumGap = minimumGap;
        this.timeHeadway = timeHeadway;
        this.maximumSpacing = maximumSpacing;
        this.defaultCruisingSpeed = defaultCruisingSpeed;
    }

    /**
     * Constructs an approach lane with custom geometry and default following parameters.
     *
     * @param direction            compass direction of approach
     * @param laneLength           total road length in meters
     * @param stopLinePosition     distance from start to the stop line in meters
     * @param minimumGap           minimum buffer between vehicles in meters
     * @param defaultCruisingSpeed standard travel speed in m/s
     */
    public ApproachLane(Direction direction,
                        double laneLength,
                        double stopLinePosition,
                        double minimumGap,
                        double defaultCruisingSpeed) {
        this(direction, laneLength, stopLinePosition, minimumGap,
                DEFAULT_TIME_HEADWAY, DEFAULT_MAXIMUM_SPACING, defaultCruisingSpeed);
    }

    /**
     * Convenience constructor with default city street dimensions and following parameters:
     * 200m total road, stop line at 150m, 3m minimum gap, 0.8s headway,
     * 10m preferred spacing, 10.0 m/s (~36 km/h) cruising speed.
     */
    public ApproachLane(Direction direction) {
        this(direction, DEFAULT_LANE_LENGTH, DEFAULT_STOP_LINE_POSITION,
                DEFAULT_MINIMUM_GAP, DEFAULT_TIME_HEADWAY, DEFAULT_MAXIMUM_SPACING,
                DEFAULT_CRUISING_SPEED);
    }

    /**
     * Checks if a new vehicle can safely spawn at the entrance without overlapping an existing vehicle.
     *
     * @return true if space is available at position 0.0, false otherwise
     */
    public boolean canSpawnVehicle() {
        if (vehicles.isEmpty()) {
            return true;
        }
        Vehicle lastVehicle = vehicles.get(vehicles.size() - 1);
        double rearBumper = lastVehicle.getPosition() - lastVehicle.getLength();
        return rearBumper >= desiredFollowingGap(defaultCruisingSpeed);
    }

    /**
     * Computes the desired bumper-to-bumper gap for a vehicle following at the given speed.
     * The gap grows with speed through the configured time headway and is bounded below
     * by the absolute minimum safety gap and above by the preferred maximum spacing.
     *
     * @param followingSpeed speed of the following vehicle in m/s
     * @return desired gap in meters
     */
    double desiredFollowingGap(double followingSpeed) {
        double safeDistance = Math.max(minimumGap, followingSpeed * timeHeadway);
        double preferredLimit = Math.max(maximumSpacing, minimumGap);
        return Math.max(minimumGap, Math.min(safeDistance, preferredLimit));
    }

    /**
     * Spawns a vehicle into this lane if entrance space allows.
     *
     * @param vehicle vehicle to add
     * @return true if successfully added, false if entrance was blocked
     */
    public boolean tryAddVehicle(Vehicle vehicle) {
        if (!canSpawnVehicle()) {
            return false;
        }
        vehicle.setPosition(0.0);
        vehicle.setSpeed(defaultCruisingSpeed);
        vehicles.add(vehicle);
        return true;
    }

    /**
     * Inserts an existing vehicle directly into this lane.
     * Useful for scenario initialization, queue preloading, and unit testing.
     *
     * @param vehicle vehicle to insert
     */
    public void insertVehicle(Vehicle vehicle) {
        vehicles.add(Objects.requireNonNull(vehicle, "Vehicle cannot be null"));
    }

    /**
     * Updates positions, queues, and wait times for all vehicles on this lane.
     *
     * @param deltaSeconds  elapsed time in seconds
     * @param currentSignal current signal state for this approach
     * @param currentSimTime current global simulation timestamp
     */
    public void update(double deltaSeconds, SignalColor currentSignal, double currentSimTime) {
        if (deltaSeconds <= 0) {
            return;
        }

        double followingGap = desiredFollowingGap(defaultCruisingSpeed);
        double stoppingTolerance = 1e-4;

        // Process vehicles from front to back to maintain safe following distances
        for (int i = 0; i < vehicles.size(); i++) {
            Vehicle current = vehicles.get(i);

            // Determine the maximum position allowed for this vehicle and whether
            // the binding constraint is the vehicle ahead or a fixed boundary.
            double maxAllowedPosition;
            boolean constrainedByLeader = false;

            if (i == 0) {
                // Lead vehicle: constrained only by the stop line when signal is not green
                if (!current.hasPassedStopLine()
                        && (currentSignal.mustStop() || currentSignal.isCaution())) {
                    maxAllowedPosition = stopLinePosition;
                } else {
                    maxAllowedPosition = laneLength + 100.0;
                }
            } else {
                // Trailing vehicle: constrained by the vehicle immediately ahead.
                // The leader's physical length is already accounted for by measuring
                // from its rear bumper, then adding the desired following gap.
                Vehicle leader = vehicles.get(i - 1);
                double leaderRearBumper = leader.getPosition() - leader.getLength();
                double followerMaxAhead = leaderRearBumper - followingGap;

                if (!current.hasPassedStopLine()
                        && (currentSignal.mustStop() || currentSignal.isCaution())
                        && stopLinePosition <= followerMaxAhead) {
                    // The stop line is the nearer constraint under red/yellow.
                    maxAllowedPosition = stopLinePosition;
                } else {
                    maxAllowedPosition = followerMaxAhead;
                    constrainedByLeader = true;
                }
            }

            // Update movement or stopped state. Movement is capped so a vehicle never
            // jumps past its allowed boundary or the vehicle ahead.
            double distanceToMax = maxAllowedPosition - current.getPosition();
            double constrainedSpeed = constrainedByLeader ? vehicles.get(i - 1).getSpeed() : 0.0;

            if (distanceToMax <= stoppingTolerance) {
                // Already at the boundary: match the leader so a moving platoon is not
                // falsely treated as stopped, and only waiting vehicles accumulate time.
                current.setSpeed(constrainedSpeed);
                if (current.isStopped()) {
                    current.step(deltaSeconds);
                }
            } else {
                double stepDistance = Math.min(defaultCruisingSpeed * deltaSeconds, distanceToMax);
                current.setPosition(current.getPosition() + stepDistance);
                if (stepDistance >= distanceToMax - stoppingTolerance) {
                    // Reached the boundary this tick; inherit the leader's speed when
                    // following, otherwise the vehicle has arrived at a fixed boundary.
                    current.setSpeed(constrainedSpeed);
                } else {
                    current.setSpeed(stepDistance / deltaSeconds);
                }
            }

            // Check if vehicle has actually crossed beyond the stop line into the intersection
            if (!current.hasPassedStopLine() && current.getPosition() > stopLinePosition) {
                current.setPassedStopLine(true);
            }
        }

        // Clean up vehicles that have completely left the lane
        for (int i = vehicles.size() - 1; i >= 0; i--) {
            Vehicle v = vehicles.get(i);
            if (v.getPosition() - v.getLength() >= laneLength) {
                v.setDepartureTime(currentSimTime);
                clearedVehicles.add(v);
                vehicles.remove(i);
            }
        }
    }

    /**
     * Counts how many vehicles are currently stopped in queue waiting at or upstream of the stop line.
     *
     * @return number of queued vehicles
     */
    public int getQueueLength() {
        int count = 0;
        for (Vehicle v : vehicles) {
            if (!v.hasPassedStopLine() && v.isStopped()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Gets the maximum waiting time among vehicles currently stopped in the queue.
     * Essential for the adaptive fairness algorithm to prevent vehicle starvation.
     *
     * @return maximum waiting time in seconds, or 0.0 if no vehicles are stopped
     */
    public double getMaxWaitTime() {
        double maxWait = 0.0;
        for (Vehicle v : vehicles) {
            if (!v.hasPassedStopLine() && v.isStopped()) {
                if (v.getWaitTime() > maxWait) {
                    maxWait = v.getWaitTime();
                }
            }
        }
        return maxWait;
    }

    /**
     * Counts vehicles that are moving toward the stop line and have not yet
     * crossed it. Together with {@link #getQueueLength()} this captures the full
     * upstream demand of an approach, not just vehicles already stopped.
     *
     * @return number of approaching (moving, not-yet-crossed) vehicles
     */
    public int getApproachingVehicleCount() {
        int count = 0;
        for (Vehicle v : vehicles) {
            if (!v.hasPassedStopLine() && !v.isStopped()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Average waiting time of vehicles currently stopped in the queue.
     *
     * @return average wait in seconds, or 0.0 if no vehicles are waiting
     */
    public double getAverageWaitTime() {
        double sum = 0.0;
        int count = 0;
        for (Vehicle v : vehicles) {
            if (!v.hasPassedStopLine() && v.isStopped()) {
                sum += v.getWaitTime();
                count++;
            }
        }
        return count == 0 ? 0.0 : sum / count;
    }

    /**
     * Counts all vehicles (moving or stopped) that have not yet crossed the stop line.
     *
     * @return upstream vehicle demand
     */
    public int getUpstreamVehicleCount() {
        int count = 0;
        for (Vehicle v : vehicles) {
            if (!v.hasPassedStopLine()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns an unmodifiable view of active vehicles on this lane.
     */
    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }

    /**
     * Returns the total count of vehicles that have completed passage through this lane.
     */
    public int getClearedVehicleCount() {
        return clearedVehicles.size();
    }

    /**
     * Returns an unmodifiable view of cleared vehicles.
     */
    public List<Vehicle> getClearedVehicles() {
        return Collections.unmodifiableList(clearedVehicles);
    }

    /**
     * Clears all active and cleared vehicles from this lane.
     */
    public void clear() {
        vehicles.clear();
        clearedVehicles.clear();
    }

    public Direction getDirection() {
        return direction;
    }

    public double getLaneLength() {
        return laneLength;
    }

    public double getStopLinePosition() {
        return stopLinePosition;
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

    public double getDesiredFollowingGap() {
        return desiredFollowingGap(defaultCruisingSpeed);
    }

    public double getDefaultCruisingSpeed() {
        return defaultCruisingSpeed;
    }
}
