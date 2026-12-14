package com.trafficflow.controller;

import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;

/**
 * Common contract for traffic signal scheduling strategies.
 * Provides a uniform interface for both fixed-time cyclic controllers
 * and dynamic adaptive controllers.
 * Completely decoupled from JavaFX and the presentation layer.
 */
public interface SignalController {

    /**
     * Steps the controller forward in time, evaluates traffic conditions,
     * updates signal phase timers, and synchronizes the intersection state.
     *
     * @param deltaSeconds elapsed simulation time in seconds
     * @param intersection the intersection model to monitor and control
     */
    void update(double deltaSeconds, Intersection intersection);

    /**
     * Returns the currently active traffic phase.
     *
     * @return current TrafficPhase
     */
    TrafficPhase getCurrentPhase();

    /**
     * Retrieves the signal color currently displayed for a specific approach.
     *
     * @param direction approach direction
     * @return active SignalColor
     */
    SignalColor getSignal(Direction direction);

    /**
     * Returns the elapsed time in seconds that the current phase has been continuously active.
     *
     * @return duration in seconds
     */
    double getTimeInCurrentPhase();

    /**
     * Indicates whether the controller is currently executing a clearance transition
     * (i.e. displaying YELLOW or ALL_RED).
     *
     * @return true if transitioning between greens, false if in steady green
     */
    boolean isInTransition();

    /**
     * Resets the controller to its initial state.
     */
    void reset();

    /**
     * Returns a human-readable name of the controller strategy.
     *
     * @return controller strategy name
     */
    String getName();

    /**
     * Returns the remaining green time in seconds for the currently active
     * corridor, or 0 if the active direction is not green. Controllers that do
     * not model a countdown return 0 by default.
     *
     * @return remaining green time in seconds
     */
    default double getRemainingGreenTime() {
        return 0.0;
    }

    /**
     * Predicts the time in seconds until the given approach direction is next
     * green. Returns 0 if the direction is already green. Controllers that do
     * not model a prediction return 0 by default.
     *
     * @param direction approach direction
     * @return predicted seconds until green
     */
    default double getExpectedGreenIn(Direction direction) {
        return 0.0;
    }

    /**
     * Returns the remaining yellow clearance time in seconds for the active
     * corridor, or 0 if the active direction is not yellow.
     *
     * @return remaining yellow time in seconds
     */
    default double getRemainingYellowTime() {
        return 0.0;
    }

    /**
     * Enables or disables the controller's own automatic phase advancement.
     * When disabled, the controller holds the current green phase until an
     * external request drives a safe transition. Used by MANUAL operating mode.
     *
     * @param enabled true to allow automatic decisions, false to hold
     */
    default void setAutoAdvance(boolean enabled) {
        // Controllers without automatic decisions may ignore this.
    }

    /**
     * @return whether automatic phase advancement is currently enabled
     */
    default boolean isAutoAdvanceEnabled() {
        return true;
    }

    /**
     * Requests that a specific green corridor be served, routing the change
     * through the safe GREEN → YELLOW → ALL_RED → GREEN transition state.
     * Used by manual and emergency control. The request does not bypass signal
     * safety and is only honoured when the controller can transition safely.
     *
     * @param targetGreen     the green phase to serve (NS_GREEN or EW_GREEN)
     * @param greenDurationSec requested green duration in seconds
     * @return true if the request was accepted
     */
    default boolean requestGreenPriority(TrafficPhase targetGreen, double greenDurationSec) {
        return false;
    }

    /**
     * Cancels any active green-priority override, returning control to the
     * controller's normal strategy.
     */
    default void cancelGreenPriority() {
    }

    /**
     * @return true while a manual/emergency green-priority override is active
     */
    default boolean isGreenPriorityActive() {
        return false;
    }
}
