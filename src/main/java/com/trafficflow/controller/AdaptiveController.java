package com.trafficflow.controller;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;

import java.util.Objects;

/**
 * Intelligent, demand-based adaptive traffic signal controller.
 *
 * <p>Each green phase receives a dynamically allocated duration derived from the
 * observed demand on its corridor, including:</p>
 * <ul>
 *   <li>queued (stopped) vehicles,</li>
 *   <li>moving vehicles still approaching the stop line,</li>
 *   <li>the longest waiting time, and</li>
 *   <li>the fairness needs of the opposing corridor.</li>
 * </ul>
 *
 * <p>The allocation maps a weighted demand load onto the configured
 * {@code [minGreen, maxGreen]} window. Low demand yields short greens; high demand
 * yields longer greens up to the maximum. A green is extended in fixed
 * {@code greenExtension} intervals while the active corridor still dominates,
 * and it is never extended beyond {@code maxGreen} when opposing traffic is
 * waiting. Fairness and gap-out rules prevent starvation and unnecessary
 * switching.</p>
 *
 * <p>Signal safety is always routed through {@link PhaseTransitionState}:
 * GREEN → YELLOW → ALL_RED → NEXT GREEN.</p>
 */
public class AdaptiveController implements SignalController {

    /** Weighted load at which the allocator reaches the maximum green. */
    private static final double DEMAND_SATURATION_LOAD = 20.0;

    /** Relative weight of a moving (approaching) vehicle compared with a queued one. */
    private static final double DEFAULT_APPROACHING_WEIGHT = 0.5;

    private final double minGreenDuration;
    private final double maxGreenDuration;
    private final double fairnessThreshold;
    private final double queueWeight;
    private final double waitWeight;
    private final double approachingWeight;
    private final double hysteresis;
    private final double greenExtensionInterval;
    private final SignalTimingConfig timingConfig;

    private final PhaseTransitionState transitionState;
    private final SignalOverride override = new SignalOverride();
    private boolean autoAdvance = true;
    private String lastDecisionReason = "Initial state";

    /** End of the currently scheduled green, measured from green onset (seconds). */
    private double scheduledGreenEnd;
    /** Green phase for which {@link #scheduledGreenEnd} was computed. */
    private TrafficPhase scheduledPhase;
    /** Cached demand-based duration predictions for each corridor. */
    private double predictedNsGreen;
    private double predictedEwGreen;

    /**
     * Constructs an AdaptiveController from a validated timing configuration and
     * demand-scoring weights.
     *
     * @param timingConfig   signal timing parameters (min/max green, yellow, all-red, extension, fairness)
     * @param queueWeight    importance weight per queued vehicle (e.g. 1.0)
     * @param waitWeight     importance weight per second of max waiting time (e.g. 0.5)
     * @param hysteresis     score buffer required to initiate a switch (e.g. 5.0)
     */
    public AdaptiveController(SignalTimingConfig timingConfig,
                              double queueWeight,
                              double waitWeight,
                              double hysteresis) {
        Objects.requireNonNull(timingConfig, "SignalTimingConfig cannot be null");
        if (queueWeight < 0 || waitWeight < 0) {
            throw new IllegalArgumentException("Weights cannot be negative");
        }
        if (!Double.isFinite(hysteresis) || hysteresis < 0) {
            throw new IllegalArgumentException("Hysteresis cannot be negative");
        }

        this.timingConfig = timingConfig;
        this.minGreenDuration = timingConfig.getMinGreenDuration();
        this.maxGreenDuration = timingConfig.getMaxGreenDuration();
        this.fairnessThreshold = timingConfig.getFairnessThreshold();
        this.greenExtensionInterval = timingConfig.getGreenExtensionInterval();
        this.queueWeight = queueWeight;
        this.waitWeight = waitWeight;
        this.approachingWeight = DEFAULT_APPROACHING_WEIGHT;
        this.hysteresis = hysteresis;
        this.transitionState = new PhaseTransitionState(
                TrafficPhase.NS_GREEN,
                timingConfig.getYellowDuration(),
                timingConfig.getAllRedDuration());
        this.scheduledGreenEnd = minGreenDuration;
        this.scheduledPhase = null;
        this.predictedNsGreen = minGreenDuration;
        this.predictedEwGreen = minGreenDuration;
    }

    /**
     * Constructs an AdaptiveController with explicit legacy timing parameters.
     * Retained for backward compatibility with existing tests and callers.
     *
     * @param minGreenDuration  minimum allowable green time in seconds
     * @param maxGreenDuration  maximum allowable green time before forced switch in seconds
     * @param yellowDuration    duration of yellow clearance in seconds
     * @param allRedDuration    duration of all-red clearance in seconds
     * @param fairnessThreshold waiting time threshold (seconds) that forces a fairness override
     * @param queueWeight       importance weight per queued vehicle
     * @param waitWeight        importance weight per second of max waiting time
     * @param hysteresis        score buffer required to initiate a switch
     */
    public AdaptiveController(double minGreenDuration,
                              double maxGreenDuration,
                              double yellowDuration,
                              double allRedDuration,
                              double fairnessThreshold,
                              double queueWeight,
                              double waitWeight,
                              double hysteresis) {
        this(new SignalTimingConfig(minGreenDuration, maxGreenDuration, yellowDuration,
                        allRedDuration, SignalTimingConfig.DEFAULT_GREEN_EXTENSION, fairnessThreshold),
                queueWeight, waitWeight, hysteresis);
    }

    /**
     * Convenience constructor using the recommended default timing profile.
     */
    public AdaptiveController() {
        this(SignalTimingConfig.defaults(), 1.0, 0.5, 5.0);
    }

    @Override
    public void update(double deltaSeconds, Intersection intersection) {
        Objects.requireNonNull(intersection, "Intersection cannot be null");
        if (!Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0) {
            return;
        }

        // Refresh demand predictions for both corridors on every tick so the
        // countdown/estimate API stays synchronized with the simulation.
        refreshPredictions(intersection);

        // Advance transition timers
        transitionState.update(deltaSeconds);

        // Manual/emergency green-priority override takes precedence, but still
        // routes through the safe transition state machine.
        if (override.drive(transitionState, deltaSeconds, intersection)) {
            scheduledPhase = null;
            if (override.isActive()) {
                return;
            }
            // Override just ended; fall through so normal strategy can resume.
        }

        // If currently in a clearance transition (YELLOW or ALL_RED), do not evaluate decisions
        if (transitionState.isInTransition()) {
            scheduledPhase = null;
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        // Manual mode holds the current phase until an explicit request arrives.
        if (!autoAdvance) {
            scheduledPhase = null;
            lastDecisionReason = "Holding: automatic advancement disabled (manual mode)";
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        TrafficPhase current = transitionState.getCurrentPhase();
        double timeInGreen = transitionState.getTimeInCurrentPhase();

        // Initialize the demand-based green allocation when a new green begins.
        if (scheduledPhase != current || scheduledGreenEnd <= 0.0) {
            scheduledGreenEnd = allocateGreenDuration(intersection, current == TrafficPhase.NS_GREEN);
            scheduledPhase = current;
        }

        boolean isNorthSouth = (current == TrafficPhase.NS_GREEN);
        TrafficPhase targetPhase = isNorthSouth ? TrafficPhase.EW_GREEN : TrafficPhase.NS_GREEN;

        int activeQueue = intersection.getCorridorQueue(isNorthSouth);
        int activeApproaching = intersection.getCorridorApproaching(isNorthSouth);
        double activeWait = intersection.getCorridorMaxWait(isNorthSouth);

        int opposingQueue = intersection.getCorridorQueue(!isNorthSouth);
        int opposingApproaching = intersection.getCorridorApproaching(!isNorthSouth);
        double opposingWait = intersection.getCorridorMaxWait(!isNorthSouth);

        boolean opposingHasDemand = opposingQueue > 0 || opposingApproaching > 0 || opposingWait > 0.001;

        double activeScore = demandScore(activeQueue, activeApproaching, activeWait);
        double opposingScore = demandScore(opposingQueue, opposingApproaching, opposingWait);

        // Guard 1: Minimum Green Duration must be respected
        if (timeInGreen < minGreenDuration) {
            lastDecisionReason = "Holding: minimum green not reached ("
                    + fmt(timeInGreen) + "s / " + fmt(minGreenDuration) + "s)";
            intersection.setPhase(current);
            return;
        }

        // Guard 2: If the opposing corridor has zero demand, extend while nobody is waiting.
        if (!opposingHasDemand) {
            scheduledGreenEnd = maxGreenDuration;
            lastDecisionReason = "Extending: opposing corridor has no demand";
            intersection.setPhase(current);
            return;
        }

        // Rule 3: Maximum Green Duration exceeded while opposing traffic is waiting
        if (timeInGreen >= maxGreenDuration - 1e-9) {
            lastDecisionReason = "Switching: maximum green limit reached ("
                    + fmt(timeInGreen) + "s >= " + fmt(maxGreenDuration) + "s)";
            transitionState.initiateTransition(targetPhase);
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        // Rule 4: Fairness & anti-starvation safeguard
        if (opposingWait >= fairnessThreshold) {
            lastDecisionReason = "Switching: fairness threshold triggered (opposing wait "
                    + fmt(opposingWait) + "s >= " + fmt(fairnessThreshold) + "s)";
            transitionState.initiateTransition(targetPhase);
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        // Rule 5: Active corridor exhausted (gap-out / early cut-off)
        if (activeQueue == 0 && activeApproaching == 0) {
            lastDecisionReason = "Switching: active corridor cleared, opposing demand waiting";
            transitionState.initiateTransition(targetPhase);
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        // Rule 6: Weighted demand comparison with hysteresis
        if (opposingScore > activeScore + hysteresis) {
            lastDecisionReason = "Switching: opposing demand (" + fmt(opposingScore)
                    + ") exceeds active demand (" + fmt(activeScore) + ") by hysteresis";
            transitionState.initiateTransition(targetPhase);
            intersection.setPhase(transitionState.getCurrentPhase());
            return;
        }

        // Rule 7: Demand-based green allocation reached
        if (timeInGreen >= scheduledGreenEnd - 1e-9) {
            if (opposingScore >= activeScore - hysteresis) {
                lastDecisionReason = "Switching: allocated green reached (" + fmt(scheduledGreenEnd)
                        + "s) with comparable opposing demand";
                transitionState.initiateTransition(targetPhase);
                intersection.setPhase(transitionState.getCurrentPhase());
                return;
            }
            // Active corridor still dominates: extend by one interval, bounded by max green.
            scheduledGreenEnd = Math.min(maxGreenDuration, scheduledGreenEnd + greenExtensionInterval);
            lastDecisionReason = "Extending: allocated green reached, active demand dominant; extended to "
                    + fmt(scheduledGreenEnd) + "s";
            intersection.setPhase(current);
            return;
        }

        lastDecisionReason = "Holding: allocated green " + fmt(scheduledGreenEnd)
                + "s, remaining " + fmt(Math.max(0.0, scheduledGreenEnd - timeInGreen)) + "s";
        intersection.setPhase(current);
    }

    /**
     * Allocates a green duration for the given corridor from its current demand.
     * Low demand maps to a short green; heavy demand maps toward the configured
     * maximum.
     */
    public double allocateGreenDuration(Intersection intersection, boolean northSouth) {
        Objects.requireNonNull(intersection, "Intersection cannot be null");
        int queue = intersection.getCorridorQueue(northSouth);
        int approaching = intersection.getCorridorApproaching(northSouth);
        double maxWait = intersection.getCorridorMaxWait(northSouth);
        return allocateGreenDuration(queue, approaching, maxWait);
    }

    /**
     * Pure demand-to-green allocation function.
     *
     * @param queueLength  queued vehicles on the corridor
     * @param approaching  moving vehicles approaching the stop line
     * @param maxWaitSecs  longest waiting time on the corridor
     * @return green duration within the configured [min, max] window
     */
    public double allocateGreenDuration(int queueLength, int approaching, double maxWaitSecs) {
        double load = queueWeight * Math.max(0, queueLength)
                + approachingWeight * Math.max(0, approaching)
                + waitWeight * Math.max(0.0, maxWaitSecs);
        double saturation = Math.min(1.0, load / DEMAND_SATURATION_LOAD);
        double green = minGreenDuration + (maxGreenDuration - minGreenDuration) * saturation;
        return Math.min(maxGreenDuration, Math.max(minGreenDuration, green));
    }

    private void refreshPredictions(Intersection intersection) {
        predictedNsGreen = allocateGreenDuration(intersection, true);
        predictedEwGreen = allocateGreenDuration(intersection, false);
    }

    /**
     * Calculates the composite demand score for a corridor using queued and
     * approaching vehicles plus the longest wait.
     */
    public double demandScore(int queueCount, int approachingCount, double maxWaitSecs) {
        return (queueWeight * Math.max(0, queueCount))
                + (approachingWeight * Math.max(0, approachingCount))
                + (waitWeight * Math.max(0.0, maxWaitSecs));
    }

    /**
     * Calculates the composite demand score for a corridor.
     * Score = (queueWeight * queueCount) + (waitWeight * maxWaitSeconds)
     */
    public double calculateScore(int queueCount, double maxWaitSecs) {
        return (queueWeight * queueCount) + (waitWeight * maxWaitSecs);
    }

    /**
     * Calculates the real-time demand score for the North-South corridor.
     */
    public double getNorthSouthDemand(Intersection intersection) {
        return demandScore(
                intersection.getCorridorQueue(true),
                intersection.getCorridorApproaching(true),
                intersection.getCorridorMaxWait(true));
    }

    /**
     * Calculates the real-time demand score for the East-West corridor.
     */
    public double getEastWestDemand(Intersection intersection) {
        return demandScore(
                intersection.getCorridorQueue(false),
                intersection.getCorridorApproaching(false),
                intersection.getCorridorMaxWait(false));
    }

    @Override
    public TrafficPhase getCurrentPhase() {
        return transitionState.getCurrentPhase();
    }

    @Override
    public SignalColor getSignal(Direction direction) {
        return transitionState.getSignal(direction);
    }

    @Override
    public double getTimeInCurrentPhase() {
        return transitionState.getTimeInCurrentPhase();
    }

    @Override
    public boolean isInTransition() {
        return transitionState.isInTransition();
    }

    @Override
    public void reset() {
        transitionState.reset(TrafficPhase.NS_GREEN);
        override.cancel();
        autoAdvance = true;
        scheduledPhase = null;
        scheduledGreenEnd = minGreenDuration;
        predictedNsGreen = minGreenDuration;
        predictedEwGreen = minGreenDuration;
        lastDecisionReason = "Reset to initial state";
    }

    @Override
    public String getName() {
        return "Adaptive Controller";
    }

    /**
     * Returns the remaining green time for the currently active corridor, in seconds.
     * Returns 0 when the active direction is not green.
     */
    @Override
    public double getRemainingGreenTime() {
        if (!transitionState.getCurrentPhase().isGreen()) {
            return 0.0;
        }
        if (override.isActive() && override.isHolding()) {
            return Math.max(0.0, override.getRemainingGreen());
        }
        return Math.max(0.0, scheduledGreenEnd - transitionState.getTimeInCurrentPhase());
    }

    /**
     * Predicts the time in seconds until the given approach direction is next green.
     * Returns 0 if the direction is already green. This is a live prediction derived
     * from the current demand allocation and clearance intervals; it may change as
     * the controller recalculates upcoming phases.
     */
    @Override
    public double getExpectedGreenIn(Direction direction) {
        Objects.requireNonNull(direction, "Direction cannot be null");
        TrafficPhase current = transitionState.getCurrentPhase();
        double timeInPhase = transitionState.getTimeInCurrentPhase();

        if (!transitionState.isInTransition()) {
            if (current.getSignal(direction) == SignalColor.GREEN) {
                return 0.0;
            }
            double activeRemaining = Math.max(0.0, scheduledGreenEnd - timeInPhase);
            return activeRemaining + yellowDuration() + allRedDuration();
        }

        TrafficPhase targetGreen = transitionState.getTargetGreenPhase();
        double timeToNextGreen;
        if (current.isYellow()) {
            timeToNextGreen = Math.max(0.0, yellowDuration() - timeInPhase) + allRedDuration();
        } else if (current.isAllRed()) {
            timeToNextGreen = Math.max(0.0, allRedDuration() - timeInPhase);
        } else {
            timeToNextGreen = 0.0;
        }

        if (targetGreen == null) {
            return timeToNextGreen;
        }
        if (targetGreen.getSignal(direction) == SignalColor.GREEN) {
            return timeToNextGreen;
        }
        double upcomingGreen = (targetGreen == TrafficPhase.NS_GREEN) ? predictedNsGreen : predictedEwGreen;
        return timeToNextGreen + upcomingGreen + yellowDuration() + allRedDuration();
    }

    private double yellowDuration() {
        return transitionState.getYellowDuration();
    }

    /**
     * Remaining yellow clearance time for the active corridor, or 0 when not yellow.
     */
    @Override
    public double getRemainingYellowTime() {
        if (!transitionState.getCurrentPhase().isYellow()) {
            return 0.0;
        }
        return Math.max(0.0, yellowDuration() - transitionState.getTimeInCurrentPhase());
    }

    private double allRedDuration() {
        return transitionState.getAllRedDuration();
    }

    private static String fmt(double value) {
        return String.format("%.1f", value);
    }

    public SignalTimingConfig getTimingConfig() {
        return timingConfig;
    }

    @Override
    public void setAutoAdvance(boolean enabled) {
        this.autoAdvance = enabled;
    }

    @Override
    public boolean isAutoAdvanceEnabled() {
        return autoAdvance;
    }

    @Override
    public boolean requestGreenPriority(TrafficPhase targetGreen, double greenDurationSec) {
        return override.request(targetGreen, greenDurationSec);
    }

    @Override
    public void cancelGreenPriority() {
        override.cancel();
    }

    @Override
    public boolean isGreenPriorityActive() {
        return override.isActive();
    }

    public double getPriorityRemainingGreen() {
        return override.getRemainingGreen();
    }

    public double getMinGreenDuration() {
        return minGreenDuration;
    }

    public double getMaxGreenDuration() {
        return maxGreenDuration;
    }

    public double getFairnessThreshold() {
        return fairnessThreshold;
    }

    public double getQueueWeight() {
        return queueWeight;
    }

    public double getWaitWeight() {
        return waitWeight;
    }

    public double getApproachingWeight() {
        return approachingWeight;
    }

    public double getHysteresis() {
        return hysteresis;
    }

    public double getGreenExtensionInterval() {
        return greenExtensionInterval;
    }

    public double getYellowDuration() {
        return transitionState.getYellowDuration();
    }

    public double getAllRedDuration() {
        return transitionState.getAllRedDuration();
    }

    /**
     * Returns the currently scheduled green end (from green onset) for the active
     * corridor. Useful for analytics and the countdown display.
     */
    public double getScheduledGreenDuration() {
        return scheduledGreenEnd;
    }

    public String getLastDecisionReason() {
        return lastDecisionReason;
    }
}
