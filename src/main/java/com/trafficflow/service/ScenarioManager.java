package com.trafficflow.service;

import com.trafficflow.config.EmergencyEvent;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.engine.SimulationEngine;
import com.trafficflow.model.Direction;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Applies a {@link TrafficScenario} to a running simulation and triggers its
 * scheduled emergency-vehicle events.
 *
 * <p>Changing the scenario during simulation only updates arrival rates and the
 * emergency schedule. Existing vehicles are left untouched, so changing a
 * scenario can never create invalid vehicle positions or corrupt the simulation
 * state. Emergency event offsets are measured from the moment the scenario is
 * applied, which keeps mid-simulation changes well-defined.</p>
 */
public class ScenarioManager {

    private static final double EVENT_GRACE_PERIOD = 30.0;

    private TrafficScenario scenario;
    private final Set<Integer> firedEventIndices = new HashSet<>();
    private double scheduleOrigin = 0.0;

    public ScenarioManager(TrafficScenario scenario) {
        this.scenario = Objects.requireNonNull(scenario, "Scenario cannot be null");
    }

    public TrafficScenario getScenario() {
        return scenario;
    }

    /**
     * Applies the scenario's arrival rates to the engine and resets the event
     * schedule to the engine's current time.
     */
    public void applyTo(SimulationEngine engine) {
        Objects.requireNonNull(engine, "Engine cannot be null");
        applyRates(engine);
        scheduleOrigin = engine.getCurrentSimTime();
        firedEventIndices.clear();
    }

    /**
     * Switches to a different scenario without resetting the simulation.
     * Arrival rates update immediately; scheduled emergency offsets restart from
     * the current simulation time. No existing vehicle is moved or removed.
     */
    public void changeScenario(SimulationEngine engine, TrafficScenario newScenario) {
        Objects.requireNonNull(engine, "Engine cannot be null");
        this.scenario = Objects.requireNonNull(newScenario, "Scenario cannot be null");
        applyRates(engine);
        scheduleOrigin = engine.getCurrentSimTime();
        firedEventIndices.clear();
    }

    private void applyRates(SimulationEngine engine) {
        for (Direction dir : Direction.values()) {
            engine.getSpawner().setArrivalRate(dir, scenario.arrivalRates().get(dir));
        }
    }

    /**
     * Triggers any due emergency events for the engine's current simulation time.
     *
     * @return number of emergency vehicles injected this call
     */
    public int update(SimulationEngine engine) {
        Objects.requireNonNull(engine, "Engine cannot be null");
        return update(engine.getCurrentSimTime(), engine);
    }

    /**
     * Triggers any due emergency events for an explicit simulation time.
     *
     * @param simTime current simulation time
     * @param engine  target engine
     * @return number of emergency vehicles injected this call
     */
    public int update(double simTime, SimulationEngine engine) {
        int injected = 0;
        List<EmergencyEvent> events = scenario.emergencyEvents();
        for (int i = 0; i < events.size(); i++) {
            if (firedEventIndices.contains(i)) {
                continue;
            }
            EmergencyEvent event = events.get(i);
            double dueTime = scheduleOrigin + event.triggerTimeSeconds();
            if (simTime + 1e-9 >= dueTime) {
                var vehicle = engine.spawnEmergencyVehicle(event.direction(), event.vehicleType());
                if (vehicle != null) {
                    injected++;
                    firedEventIndices.add(i);
                } else if (simTime - dueTime >= EVENT_GRACE_PERIOD) {
                    // Entrance remained blocked for too long; skip to avoid endless retries.
                    firedEventIndices.add(i);
                }
            }
        }
        return injected;
    }

    public int getFiredEventCount() {
        return firedEventIndices.size();
    }
}
