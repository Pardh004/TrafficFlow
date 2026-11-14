package com.trafficflow.app;

import com.trafficflow.analytics.PerformanceComparison;
import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.controller.AdaptiveController;
import com.trafficflow.controller.FixedTimeController;
import com.trafficflow.controller.SignalController;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyStatus;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.service.ManualRequest;
import com.trafficflow.service.OperatingMode;
import com.trafficflow.service.ScenarioManager;
import com.trafficflow.service.TrafficManagementService;

import java.util.List;
import java.util.Objects;

/**
 * Application-level controller that owns the simulation engine, signal
 * management service and scenario manager.
 *
 * <p>The JavaFX layer talks only to this class: it submits commands (start,
 * pause, reset, mode changes, manual/emergency requests) and consumes immutable
 * {@link TrafficSnapshot}s. It never mutates simulation internals directly, and
 * all decision logic lives here or below.</p>
 */
public class TrafficSystemController {

    /** Selectable signal-control algorithms. */
    public enum ControllerAlgorithm {
        ADAPTIVE("Adaptive"),
        FIXED_TIME("Fixed-Time");

        private final String displayName;

        ControllerAlgorithm(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final SignalTimingConfig timing;
    private final long seed;
    private final double duration;
    private final double timeStep;
    private final double cruisingSpeed;
    private final double minimumGap;
    private final double timeHeadway;
    private final double maximumSpacing;

    private TrafficScenario activeScenario;
    private ControllerAlgorithm algorithm;
    private OperatingMode operatingMode;

    private SimulationEngine engine;
    private TrafficManagementService service;
    private ScenarioManager scenarioManager;

    public TrafficSystemController(SimulationConfig template, TrafficScenario scenario) {
        Objects.requireNonNull(template, "Template config cannot be null");
        this.activeScenario = Objects.requireNonNull(scenario, "Scenario cannot be null");
        this.timing = template.getSignalTiming();
        this.seed = template.getRandomSeed();
        this.duration = template.getSimulationDuration();
        this.timeStep = template.getTimeStep();
        this.cruisingSpeed = template.getCruisingSpeed();
        this.minimumGap = template.getMinimumGap();
        this.timeHeadway = template.getTimeHeadway();
        this.maximumSpacing = template.getMaximumSpacing();
        this.algorithm = ControllerAlgorithm.ADAPTIVE;
        this.operatingMode = OperatingMode.ADAPTIVE;
        rebuild();
    }

    private void rebuild() {
        SimulationConfig config = SimulationConfig.builder()
                .duration(duration)
                .timeStep(timeStep)
                .arrivalRates(activeScenario.arrivalRates())
                .seed(seed)
                .cruisingSpeed(cruisingSpeed)
                .minimumGap(minimumGap)
                .timeHeadway(timeHeadway)
                .maximumSpacing(maximumSpacing)
                .signalTiming(timing)
                .build();

        SignalController delegate = (algorithm == ControllerAlgorithm.FIXED_TIME)
                ? new FixedTimeController(30.0, 30.0, timing.getYellowDuration(), timing.getAllRedDuration())
                : new AdaptiveController(timing, 1.0, 0.5, 5.0);

        this.service = new TrafficManagementService(delegate, operatingMode, timing);
        this.engine = new SimulationEngine(config, service);
        this.scenarioManager = new ScenarioManager(activeScenario);
        this.scenarioManager.applyTo(engine);
    }

    // --- Lifecycle ---

    public void start() {
        engine.start();
    }

    public void pause() {
        engine.pause();
    }

    public void resume() {
        engine.resume();
    }

    /**
     * Resets the simulation clock, vehicles and controllers, and re-applies the
     * active scenario's arrival rates and emergency schedule.
     */
    public void reset() {
        engine.reset();
        scenarioManager.applyTo(engine);
    }

    public void setSpeedMultiplier(double multiplier) {
        engine.setSpeedMultiplier(multiplier);
    }

    public double getSpeedMultiplier() {
        return engine.getSpeedMultiplier();
    }

    /**
     * Advances the simulation by a real-world frame delta and triggers any due
     * scenario events. Call from the animation loop only.
     */
    public void update(double realDeltaSeconds) {
        engine.update(realDeltaSeconds);
        scenarioManager.update(engine);
    }

    /**
     * Produces an immutable snapshot for rendering. Always reflects the active
     * operating mode and emergency status.
     */
    public TrafficSnapshot createSnapshot() {
        return engine.createTrafficSnapshot(operatingMode.name(), service.getEmergencyStatus());
    }

    // --- Controller / mode selection ---

    /**
     * Switches the underlying signal algorithm. Because the two algorithms keep
     * independent state, this rebuilds the simulation (reset).
     */
    public void setControllerAlgorithm(ControllerAlgorithm newAlgorithm) {
        Objects.requireNonNull(newAlgorithm, "Algorithm cannot be null");
        if (newAlgorithm == algorithm) {
            return;
        }
        boolean wasRunning = engine.isRunning();
        algorithm = newAlgorithm;
        operatingMode = (newAlgorithm == ControllerAlgorithm.FIXED_TIME)
                ? OperatingMode.FIXED_TIME : OperatingMode.ADAPTIVE;
        rebuild();
        if (wasRunning) {
            engine.start();
        }
    }

    /**
     * Sets the operating mode. Selecting FIXED_TIME switches the underlying
     * algorithm if necessary; ADAPTIVE/MANUAL use the adaptive algorithm.
     */
    public void setOperatingMode(OperatingMode newMode) {
        Objects.requireNonNull(newMode, "Operating mode cannot be null");
        boolean wasRunning = engine.isRunning();

        if (newMode == OperatingMode.FIXED_TIME) {
            if (algorithm != ControllerAlgorithm.FIXED_TIME) {
                algorithm = ControllerAlgorithm.FIXED_TIME;
                operatingMode = OperatingMode.FIXED_TIME;
                rebuild();
                if (wasRunning) {
                    engine.start();
                }
            } else {
                operatingMode = OperatingMode.FIXED_TIME;
                service.setOperatingMode(OperatingMode.FIXED_TIME);
            }
            return;
        }

        if (algorithm != ControllerAlgorithm.ADAPTIVE) {
            algorithm = ControllerAlgorithm.ADAPTIVE;
            operatingMode = newMode;
            rebuild();
            if (wasRunning) {
                engine.start();
            }
        } else {
            operatingMode = newMode;
            service.setOperatingMode(newMode);
        }
    }

    // --- Scenario ---

    /**
     * Changes the traffic scenario. Arrival rates update immediately and existing
     * vehicles are preserved; emergency event offsets restart from now.
     */
    public void setScenario(TrafficScenario scenario) {
        Objects.requireNonNull(scenario, "Scenario cannot be null");
        this.activeScenario = scenario;
        scenarioManager.changeScenario(engine, scenario);
    }

    public TrafficScenario getScenario() {
        return activeScenario;
    }

    // --- Manual / emergency ---

    public boolean requestManualGreen(Direction direction, double durationSeconds) {
        return service.requestManualGreen(direction, durationSeconds);
    }

    public boolean activateEmergency(Direction direction) {
        return service.activateEmergencyPriority(direction);
    }

    public void cancelEmergency() {
        service.cancelEmergencyPriority();
    }

    public List<ManualRequest> getManualHistory() {
        return service.getHistory();
    }

    public EmergencyStatus getEmergencyStatus() {
        return service.getEmergencyStatus();
    }

    public boolean isEmergencyActive() {
        return service.isEmergencyActive();
    }

    // --- Getters ---

    public ControllerAlgorithm getControllerAlgorithm() {
        return algorithm;
    }

    public OperatingMode getOperatingMode() {
        return operatingMode;
    }

    public boolean isRunning() {
        return engine.isRunning();
    }

    public boolean isPaused() {
        return engine.isPaused();
    }

    public boolean isCompleted() {
        return engine.isCompleted();
    }

    public double getSimulationTime() {
        return engine.getCurrentSimTime();
    }

    public double getDuration() {
        return duration;
    }

    public SignalTimingConfig getTimingConfig() {
        return timing;
    }

    /**
     * Runs a headless fixed-time versus adaptive comparison for the active
     * scenario, using this controller's seed, duration and timing profile so both
     * strategies are measured under identical conditions.
     *
     * @return measured comparison report
     */
    public PerformanceComparison.Report runComparison() {
        SimulationConfig template = SimulationConfig.builder()
                .duration(duration)
                .timeStep(timeStep)
                .arrivalRates(activeScenario.arrivalRates())
                .seed(seed)
                .cruisingSpeed(cruisingSpeed)
                .minimumGap(minimumGap)
                .timeHeadway(timeHeadway)
                .maximumSpacing(maximumSpacing)
                .signalTiming(timing)
                .build();
        return PerformanceComparison.compare(activeScenario, template);
    }

    public SimulationEngine getEngine() {
        return engine;
    }

    public TrafficManagementService getService() {
        return service;
    }
}
