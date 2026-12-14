package com.trafficflow.controller;

import com.trafficflow.model.Intersection;
import com.trafficflow.model.TrafficPhase;

import java.util.Objects;

/**
 * Reusable green-priority override used by both the adaptive and fixed-time
 * controllers for manual and emergency requests.
 *
 * <p>The override never changes a signal directly. It asks the shared
 * {@link PhaseTransitionState} to perform a safe transition and only begins to
 * consume its requested green duration once the target green is actually
 * displayed. This guarantees GREEN → YELLOW → ALL_RED → GREEN ordering.</p>
 */
final class SignalOverride {

    private TrafficPhase targetPhase;
    private double remainingGreen;
    private boolean active;
    private boolean holding;

    /**
     * Requests a green override.
     *
     * @param targetGreen       target green phase
     * @param greenDurationSec  requested green duration in seconds
     * @return true if accepted
     */
    boolean request(TrafficPhase targetGreen, double greenDurationSec) {
        if (targetGreen == null || !targetGreen.isGreen()) {
            return false;
        }
        if (!Double.isFinite(greenDurationSec) || greenDurationSec <= 0.0) {
            return false;
        }
        this.targetPhase = targetGreen;
        this.remainingGreen = greenDurationSec;
        this.active = true;
        this.holding = false;
        return true;
    }

    /**
     * Drives the override each tick. Returns true when the override handled the
     * signal this tick (caller should not run its normal decision logic).
     * The caller must have advanced the transition state before calling.
     *
     * @param transitionState shared transition state machine
     * @param deltaSeconds    elapsed simulation time
     * @param intersection    intersection to synchronize
     * @return true if the override controlled the signal this tick
     */
    boolean drive(PhaseTransitionState transitionState, double deltaSeconds, Intersection intersection) {
        if (!active) {
            return false;
        }
        TrafficPhase current = transitionState.getCurrentPhase();

        if (transitionState.isInTransition()) {
            intersection.setPhase(current);
            return true;
        }
        if (current == targetPhase) {
            holding = true;
            remainingGreen = Math.max(0.0, remainingGreen - Math.max(0.0, deltaSeconds));
            if (remainingGreen <= 0.0) {
                cancel();
            }
            intersection.setPhase(current);
            return true;
        }
        if (current != targetPhase) {
            transitionState.initiateTransition(targetPhase);
            intersection.setPhase(transitionState.getCurrentPhase());
            return true;
        }
        intersection.setPhase(current);
        return true;
    }

    void cancel() {
        active = false;
        holding = false;
        remainingGreen = 0.0;
        targetPhase = null;
    }

    boolean isActive() {
        return active;
    }

    boolean isHolding() {
        return holding;
    }

    TrafficPhase getTargetPhase() {
        return targetPhase;
    }

    double getRemainingGreen() {
        return remainingGreen;
    }

    @Override
    public String toString() {
        return "SignalOverride{" + (active ? targetPhase : "inactive")
                + ", remaining=" + String.format("%.1f", remainingGreen) + "s}";
    }

    static void requireNonNull(Intersection intersection) {
        Objects.requireNonNull(intersection, "Intersection cannot be null");
    }
}
