package com.trafficflow.service;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.controller.SignalController;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyStatus;
import com.trafficflow.model.EmergencyVehicleType;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.Vehicle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Coordinates operating mode, manual green requests and (in later phases)
 * emergency priority on top of a {@link SignalController}.
 *
 * <p>The service is itself a {@link SignalController}, so the simulation engine
 * drives it exactly like any other strategy. Manual requests never mutate signal
 * colours directly: they are handed to the delegate controller, which routes
 * them through the safe GREEN → YELLOW → ALL_RED → GREEN transition state.</p>
 *
 * <p>Manual requests are queued and applied only when the delegate is free and
 * the active mode permits them. Every lifecycle transition is recorded in an
 * audit history.</p>
 */
public class TrafficManagementService implements SignalController {

    private final SignalController delegate;
    private final SignalTimingConfig timingConfig;

    private final Deque<ManualRequest> pending = new ArrayDeque<>();
    private final List<ManualRequest> history = new ArrayList<>();

    private OperatingMode operatingMode;
    private double elapsed = 0.0;
    private long nextRequestId = 1L;
    private ManualRequest activeRequest;
    private Intersection lastIntersection;

    private static final double EMERGENCY_MAX_DURATION = 120.0;

    private boolean emergencyActive = false;
    private boolean emergencyVehicleObserved = false;
    private Direction emergencyDirection;
    private EmergencyVehicleType emergencyVehicleType;
    private TrafficPhase emergencyPhase;
    private double emergencyStartedAt = 0.0;

    public TrafficManagementService(SignalController delegate,
                                    OperatingMode operatingMode,
                                    SignalTimingConfig timingConfig) {
        this.delegate = Objects.requireNonNull(delegate, "Delegate controller cannot be null");
        this.timingConfig = Objects.requireNonNull(timingConfig, "SignalTimingConfig cannot be null");
        this.operatingMode = Objects.requireNonNull(operatingMode, "OperatingMode cannot be null");
        delegate.setAutoAdvance(operatingMode != OperatingMode.MANUAL);
    }

    /**
     * Convenience constructor using the recommended default timing profile.
     */
    public TrafficManagementService(SignalController delegate, OperatingMode operatingMode) {
        this(delegate, operatingMode, SignalTimingConfig.defaults());
    }

    @Override
    public void update(double deltaSeconds, Intersection intersection) {
        Objects.requireNonNull(intersection, "Intersection cannot be null");
        if (!Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0) {
            return;
        }
        elapsed += deltaSeconds;
        lastIntersection = intersection;

        // Emergency priority is evaluated first and takes precedence over manual
        // requests and automatic operation.
        manageEmergency(intersection);

        // Detect completion of the previously applied manual request.
        if (activeRequest != null && !delegate.isGreenPriorityActive()) {
            history.add(activeRequest.withStatus(
                    ManualRequest.Status.COMPLETED, elapsed, "Requested green completed"));
            activeRequest = null;
        }

        applyNextPendingRequest();
        delegate.update(deltaSeconds, intersection);
    }

    /**
     * Evaluates and maintains emergency priority for the current tick.
     */
    private void manageEmergency(Intersection intersection) {
        if (emergencyActive) {
            boolean stillNeeded = intersection.hasEmergencyUpstream(isNorthSouth(emergencyPhase));
            if (stillNeeded) {
                emergencyVehicleObserved = true;
            }
            double duration = elapsed - emergencyStartedAt;

            if (duration >= EMERGENCY_MAX_DURATION) {
                cancelEmergencyInternal("Emergency priority expired");
                return;
            }
            if (emergencyVehicleObserved && !stillNeeded) {
                cancelEmergencyInternal("Emergency vehicle cleared the intersection");
                return;
            }
            // Re-arm the override if its safety duration elapsed while the vehicle
            // still requires the corridor.
            if (stillNeeded && !delegate.isGreenPriorityActive()) {
                delegate.requestGreenPriority(emergencyPhase, EMERGENCY_MAX_DURATION - duration);
            }
            return;
        }

        // Automatic detection: identify the nearest upstream emergency vehicle.
        Vehicle nearest = intersection.getNearestEmergencyVehicle();
        if (nearest != null) {
            activateEmergencyInternal(nearest.getOrigin(), nearest.getEmergencyType(), true);
        }
    }

    /**
     * Operator-initiated emergency priority request. Takes precedence over any
     * manual request and routes through the safe transition state machine.
     *
     * @param direction approach to prioritise
     * @return true if priority was activated
     */
    public boolean activateEmergencyPriority(Direction direction) {
        Objects.requireNonNull(direction, "Direction cannot be null");
        if (emergencyActive) {
            return false;
        }
        EmergencyVehicleType type = findEmergencyType(direction);
        return activateEmergencyInternal(direction, type, false);
    }

    /**
     * Cancels an active emergency priority and resumes normal operation.
     */
    public void cancelEmergencyPriority() {
        if (emergencyActive) {
            cancelEmergencyInternal("Emergency priority cancelled by operator");
        }
    }

    private EmergencyVehicleType findEmergencyType(Direction direction) {
        if (lastIntersection == null) {
            return null;
        }
        for (Vehicle v : lastIntersection.getApproach(direction).getVehicles()) {
            if (v.isEmergency() && !v.hasPassedStopLine()) {
                return v.getEmergencyType();
            }
        }
        return null;
    }

    private boolean activateEmergencyInternal(Direction direction,
                                              EmergencyVehicleType type,
                                              boolean autoDetected) {
        if (emergencyActive) {
            return false;
        }
        // Emergency priority pre-empts manual requests.
        cancelOutstandingRequests("Pre-empted by emergency priority");
        delegate.cancelGreenPriority();

        TrafficPhase targetPhase = corridorPhase(direction);
        if (!delegate.requestGreenPriority(targetPhase, EMERGENCY_MAX_DURATION)) {
            return false;
        }

        // Suppress automatic phase changes while the emergency corridor is served.
        delegate.setAutoAdvance(false);

        emergencyActive = true;
        emergencyVehicleObserved = autoDetected;
        emergencyDirection = direction;
        emergencyVehicleType = type;
        emergencyPhase = targetPhase;
        emergencyStartedAt = elapsed;
        return true;
    }

    private void cancelEmergencyInternal(String reason) {
        delegate.cancelGreenPriority();
        emergencyActive = false;
        emergencyVehicleObserved = false;
        emergencyDirection = null;
        emergencyVehicleType = null;
        emergencyPhase = null;
        emergencyStartedAt = 0.0;
        delegate.setAutoAdvance(operatingMode != OperatingMode.MANUAL);
    }

    public boolean isEmergencyActive() {
        return emergencyActive;
    }

    public EmergencyStatus getEmergencyStatus() {
        if (!emergencyActive) {
            return EmergencyStatus.inactive();
        }
        return EmergencyStatus.active(emergencyDirection, emergencyVehicleType,
                emergencyStartedAt, elapsed - emergencyStartedAt);
    }

    private static boolean isNorthSouth(TrafficPhase phase) {
        return phase == TrafficPhase.NS_GREEN;
    }

    /**
     * Requests green priority for a direction in MANUAL mode. The request is
     * queued and executed through the safe transition state machine. Conflicting
     * cross-street directions can never be green simultaneously because they map
     * to mutually exclusive NS/EW phases.
     *
     * @param direction        requested direction
     * @param requestedSeconds requested green duration in seconds
     * @return true if the request was accepted into the queue
     */
    public boolean requestManualGreen(Direction direction, double requestedSeconds) {
        Objects.requireNonNull(direction, "Direction cannot be null");

        if (operatingMode != OperatingMode.MANUAL) {
            recordRejected(direction, requestedSeconds, "Manual requests require MANUAL mode");
            return false;
        }
        if (emergencyActive) {
            recordRejected(direction, requestedSeconds, "Emergency priority is active");
            return false;
        }
        if (!Double.isFinite(requestedSeconds) || requestedSeconds <= 0.0) {
            recordRejected(direction, requestedSeconds, "Requested duration must be positive and finite");
            return false;
        }

        double clamped = Math.min(timingConfig.getMaxGreenDuration(),
                Math.max(timingConfig.getMinGreenDuration(), requestedSeconds));
        TrafficPhase targetPhase = corridorPhase(direction);

        ManualRequest request = new ManualRequest(
                nextRequestId++,
                direction,
                targetPhase,
                clamped,
                elapsed,
                ManualRequest.Status.QUEUED,
                elapsed,
                clamped == requestedSeconds
                        ? "Queued manual request"
                        : "Queued (duration clamped to safe limits)");
        history.add(request);
        pending.addLast(request);

        applyNextPendingRequest();
        return true;
    }

    private void applyNextPendingRequest() {
        if (emergencyActive || operatingMode != OperatingMode.MANUAL || delegate.isGreenPriorityActive()) {
            return;
        }
        ManualRequest next = pending.pollFirst();
        if (next == null) {
            return;
        }
        if (delegate.requestGreenPriority(next.targetPhase(), next.requestedDuration())) {
            activeRequest = next;
            history.add(next.withStatus(ManualRequest.Status.APPLIED, elapsed,
                    "Applied via safe transition"));
        } else {
            // Cannot take effect yet; keep it queued for the next tick.
            pending.addFirst(next);
        }
    }

    private void recordRejected(Direction direction, double requestedSeconds, String reason) {
        history.add(new ManualRequest(
                nextRequestId++,
                direction,
                corridorPhase(direction),
                Math.max(0.0, requestedSeconds),
                elapsed,
                ManualRequest.Status.REJECTED,
                elapsed,
                reason));
    }

    /**
     * Switches the operating mode. Entering MANUAL disables automatic phase
     * advancement; leaving MANUAL cancels pending/manual overrides and resumes
     * automatic operation.
     */
    public void setOperatingMode(OperatingMode newMode) {
        Objects.requireNonNull(newMode, "OperatingMode cannot be null");
        if (newMode == operatingMode) {
            return;
        }
        this.operatingMode = newMode;

        if (newMode == OperatingMode.MANUAL) {
            delegate.setAutoAdvance(false);
        } else {
            delegate.setAutoAdvance(!emergencyActive);
            delegate.cancelGreenPriority();
            cancelOutstandingRequests("Mode changed to " + newMode.getDisplayName());
        }
        if (emergencyActive) {
            delegate.setAutoAdvance(false);
        }
    }

    /**
     * Returns the system to adaptive automatic operation.
     */
    public void returnToAdaptive() {
        setOperatingMode(OperatingMode.ADAPTIVE);
    }

    private void cancelOutstandingRequests(String reason) {
        if (activeRequest != null) {
            history.add(activeRequest.withStatus(ManualRequest.Status.CANCELLED, elapsed, reason));
            activeRequest = null;
        }
        while (!pending.isEmpty()) {
            ManualRequest queued = pending.pollFirst();
            history.add(queued.withStatus(ManualRequest.Status.CANCELLED, elapsed, reason));
        }
    }

    /**
     * Cancels all outstanding manual requests and any active override without
     * changing the operating mode.
     */
    public void cancelManualRequests() {
        delegate.cancelGreenPriority();
        cancelOutstandingRequests("Cancelled by operator");
    }

    public OperatingMode getOperatingMode() {
        return operatingMode;
    }

    public int getPendingRequestCount() {
        return pending.size();
    }

    public ManualRequest getActiveRequest() {
        return activeRequest;
    }

    public List<ManualRequest> getHistory() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    public SignalController getDelegate() {
        return delegate;
    }

    public SignalTimingConfig getTimingConfig() {
        return timingConfig;
    }

    static TrafficPhase corridorPhase(Direction direction) {
        return switch (direction) {
            case NORTH, SOUTH -> TrafficPhase.NS_GREEN;
            case EAST, WEST -> TrafficPhase.EW_GREEN;
        };
    }

    // --- SignalController delegation ---

    @Override
    public TrafficPhase getCurrentPhase() {
        return delegate.getCurrentPhase();
    }

    @Override
    public SignalColor getSignal(Direction direction) {
        return delegate.getSignal(direction);
    }

    @Override
    public double getTimeInCurrentPhase() {
        return delegate.getTimeInCurrentPhase();
    }

    @Override
    public boolean isInTransition() {
        return delegate.isInTransition();
    }

    @Override
    public void reset() {
        delegate.reset();
        pending.clear();
        history.clear();
        activeRequest = null;
        elapsed = 0.0;
        emergencyActive = false;
        emergencyVehicleObserved = false;
        emergencyDirection = null;
        emergencyVehicleType = null;
        emergencyPhase = null;
        emergencyStartedAt = 0.0;
        lastIntersection = null;
        delegate.setAutoAdvance(operatingMode != OperatingMode.MANUAL);
    }

    @Override
    public String getName() {
        return delegate.getName() + " · " + operatingMode.getDisplayName();
    }

    @Override
    public double getRemainingGreenTime() {
        return delegate.getRemainingGreenTime();
    }

    @Override
    public double getExpectedGreenIn(Direction direction) {
        return delegate.getExpectedGreenIn(direction);
    }

    @Override
    public double getRemainingYellowTime() {
        return delegate.getRemainingYellowTime();
    }

    @Override
    public void setAutoAdvance(boolean enabled) {
        delegate.setAutoAdvance(enabled);
    }

    @Override
    public boolean isAutoAdvanceEnabled() {
        return delegate.isAutoAdvanceEnabled();
    }

    @Override
    public boolean requestGreenPriority(TrafficPhase targetGreen, double greenDurationSec) {
        return delegate.requestGreenPriority(targetGreen, greenDurationSec);
    }

    @Override
    public void cancelGreenPriority() {
        delegate.cancelGreenPriority();
    }

    @Override
    public boolean isGreenPriorityActive() {
        return delegate.isGreenPriorityActive();
    }
}
