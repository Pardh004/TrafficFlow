package com.trafficflow.config;

import com.trafficflow.model.Direction;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable description of a traffic scenario: arrival distribution per
 * direction plus an optional schedule of emergency-vehicle injections.
 *
 * <p>Scenarios can be built from the predefined {@link ScenarioPreset}s or
 * created as a custom scenario with operator-supplied arrival rates.</p>
 */
public final class TrafficScenario {

    public static final String CUSTOM_ID = "CUSTOM";

    private final String id;
    private final String displayName;
    private final String description;
    private final Map<Direction, Double> arrivalRates;
    private final List<EmergencyEvent> emergencyEvents;

    private TrafficScenario(String id,
                            String displayName,
                            String description,
                            Map<Direction, Double> arrivalRates,
                            List<EmergencyEvent> emergencyEvents) {
        this.id = Objects.requireNonNull(id, "Id cannot be null");
        this.displayName = Objects.requireNonNull(displayName, "Display name cannot be null");
        this.description = Objects.requireNonNull(description, "Description cannot be null");
        this.arrivalRates = validateRates(arrivalRates);
        this.emergencyEvents = List.copyOf(Objects.requireNonNull(emergencyEvents, "Events cannot be null"));
    }

    private static Map<Direction, Double> validateRates(Map<Direction, Double> rates) {
        Objects.requireNonNull(rates, "Arrival rates cannot be null");
        Map<Direction, Double> copy = new EnumMap<>(Direction.class);
        for (Direction dir : Direction.values()) {
            Double rate = rates.get(dir);
            if (rate == null) {
                throw new IllegalArgumentException("Missing arrival rate for " + dir);
            }
            if (!Double.isFinite(rate) || rate < 0.0) {
                throw new IllegalArgumentException("Arrival rate for " + dir + " must be non-negative and finite");
            }
            copy.put(dir, rate);
        }
        return Collections.unmodifiableMap(copy);
    }

    public static TrafficScenario fromPreset(ScenarioPreset preset) {
        Objects.requireNonNull(preset, "Preset cannot be null");
        return new TrafficScenario(preset.name(), preset.getDisplayName(), preset.getDescription(),
                preset.getArrivalRates(), preset.getEmergencyEvents());
    }

    /**
     * Creates a custom scenario with the supplied arrival rates and no scheduled
     * emergency events.
     */
    public static TrafficScenario custom(String displayName, Map<Direction, Double> arrivalRates) {
        return new TrafficScenario(CUSTOM_ID, displayName,
                "Operator-defined custom traffic distribution", arrivalRates, List.of());
    }

    public static TrafficScenario custom(String displayName,
                                         Map<Direction, Double> arrivalRates,
                                         List<EmergencyEvent> emergencyEvents) {
        return new TrafficScenario(CUSTOM_ID, displayName,
                "Operator-defined custom traffic distribution", arrivalRates, emergencyEvents);
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public Map<Direction, Double> arrivalRates() {
        return arrivalRates;
    }

    public List<EmergencyEvent> emergencyEvents() {
        return emergencyEvents;
    }

    public boolean hasEmergencyEvents() {
        return !emergencyEvents.isEmpty();
    }

    @Override
    public String toString() {
        return "TrafficScenario{" + id + ", rates=" + arrivalRates + ", events=" + emergencyEvents.size() + '}';
    }
}
