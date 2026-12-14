package com.trafficflow.controller;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.Vehicle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the demand-based green-time allocation introduced in Phase 1.
 */
public class AdaptiveTimingTest {

    private final SignalTimingConfig timing = SignalTimingConfig.defaults();

    private AdaptiveController controller() {
        return new AdaptiveController(timing, 1.0, 0.5, 5.0);
    }

    @Test
    @DisplayName("Low traffic receives a shorter green than high traffic")
    void lowTrafficGetsShorterGreenThanHighTraffic() {
        AdaptiveController c = controller();

        double low = c.allocateGreenDuration(1, 0, 0.0);
        double moderate = c.allocateGreenDuration(6, 1, 6.0);
        double high = c.allocateGreenDuration(14, 4, 25.0);

        assertTrue(low < moderate, "Low demand green must be shorter than moderate demand green");
        assertTrue(moderate < high, "Moderate demand green must be shorter than high demand green");
        assertTrue(low >= timing.getMinGreenDuration());
        assertTrue(high <= timing.getMaxGreenDuration());
    }

    @Test
    @DisplayName("Zero demand is allocated exactly the minimum green")
    void zeroDemandGetsMinimumGreen() {
        AdaptiveController c = controller();
        assertEquals(timing.getMinGreenDuration(), c.allocateGreenDuration(0, 0, 0.0), 1e-9);
    }

    @Test
    @DisplayName("Very high demand saturates at the configured maximum green")
    void veryHighDemandSaturatesAtMaximum() {
        AdaptiveController c = controller();
        double extreme = c.allocateGreenDuration(200, 200, 500.0);
        assertEquals(timing.getMaxGreenDuration(), extreme, 1e-9);
    }

    @Test
    @DisplayName("Approaching vehicles increase the allocated green time")
    void approachingVehiclesIncreaseAllocation() {
        AdaptiveController c = controller();
        double withoutApproaching = c.allocateGreenDuration(3, 0, 0.0);
        double withApproaching = c.allocateGreenDuration(3, 8, 0.0);

        assertTrue(withApproaching > withoutApproaching,
                "Moving vehicles approaching the stop line must raise demand and green time");
    }

    @Test
    @DisplayName("Approaching vehicles contribute to corridor demand scoring")
    void approachingVehiclesContributeToDemandScore() {
        AdaptiveController c = controller();
        double none = c.demandScore(0, 0, 0.0);
        double some = c.demandScore(0, 6, 0.0);

        assertEquals(0.0, none, 1e-9);
        assertTrue(some > 0.0);
    }

    @Test
    @DisplayName("Allocation function is monotonic in queue length")
    void allocationIsMonotonicInQueue() {
        AdaptiveController c = controller();
        double previous = c.allocateGreenDuration(0, 0, 0.0);
        for (int queue = 1; queue <= 30; queue++) {
            double current = c.allocateGreenDuration(queue, 0, 0.0);
            assertTrue(current >= previous,
                    "Green allocation must not decrease as demand grows (queue=" + queue + ")");
            previous = current;
        }
    }

    @Test
    @DisplayName("Intersection-aware allocation uses live corridor demand")
    void allocationUsesLiveIntersectionDemand() {
        AdaptiveController c = controller();
        Intersection intersection = new Intersection();

        double idle = c.allocateGreenDuration(intersection, true);

        // Add queued demand plus moving approaching vehicles on the North approach.
        for (int i = 0; i < 6; i++) {
            Vehicle queued = new Vehicle(i + 1, Direction.NORTH, 0.0, 0.0, 4.5);
            queued.setPosition(150.0 - i * 8.0);
            queued.step(8.0);
            intersection.getApproach(Direction.NORTH).insertVehicle(queued);
        }
        for (int i = 0; i < 3; i++) {
            Vehicle approaching = new Vehicle(100 + i, Direction.NORTH, 0.0, 8.0, 4.5);
            approaching.setPosition(40.0 + i * 20.0);
            intersection.getApproach(Direction.NORTH).insertVehicle(approaching);
        }

        double busy = c.allocateGreenDuration(intersection, true);
        assertTrue(busy > idle, "Busy corridor must receive a longer green than an idle one");
    }

    @Test
    @DisplayName("Minimum green is still respected when opposing demand is overwhelming")
    void minimumGreenStillRespected() {
        AdaptiveController c = controller();
        Intersection intersection = new Intersection();
        for (int i = 0; i < 20; i++) {
            Vehicle v = new Vehicle(i + 1, Direction.EAST, 0.0, 0.0, 4.5);
            v.setPosition(150.0 - i * 8.0);
            v.step(60.0);
            intersection.getApproach(Direction.EAST).insertVehicle(v);
        }

        for (int i = 0; i < 9; i++) {
            c.update(1.0, intersection);
            assertEquals(TrafficPhase.NS_GREEN, c.getCurrentPhase(),
                    "Minimum green must hold even under overwhelming opposing demand");
        }
        c.update(1.0, intersection);
        assertTrue(c.isInTransition() || c.getCurrentPhase() == TrafficPhase.NS_YELLOW,
                "After minimum green with overwhelming opposing demand, a safe switch must begin");
    }

    @Test
    @DisplayName("Adaptive green never exceeds configured maximum when opposing traffic waits")
    void allocatedGreenNeverExceedsMaximum() {
        AdaptiveController c = controller();
        assertTrue(c.getMaxGreenDuration() <= timing.getMaxGreenDuration());
        assertEquals(timing.getMaxGreenDuration(), c.getMaxGreenDuration(), 1e-9);
    }

    @Test
    @DisplayName("SignalTimingConfig validates parameters")
    void signalTimingValidatesParameters() {
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(0, 45, 3, 1, 2, 30));
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(20, 10, 3, 1, 2, 30));
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(10, 45, 0, 1, 2, 30));
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(10, 45, 3, -1, 2, 30));
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(10, 45, 3, 1, 0, 30));
        assertThrows(IllegalArgumentException.class, () -> new SignalTimingConfig(10, 45, 3, 1, 2, 0));
    }

    @Test
    @DisplayName("SimulationConfig carries a configurable signal timing profile")
    void simulationConfigCarriesSignalTiming() {
        SignalTimingConfig custom = SignalTimingConfig.builder()
                .minGreenDuration(12)
                .maxGreenDuration(50)
                .yellowDuration(4)
                .allRedDuration(2)
                .greenExtensionInterval(3)
                .fairnessThreshold(40)
                .build();

        SimulationConfig config = SimulationConfig.builder()
                .signalTiming(custom)
                .build();

        assertEquals(custom, config.getSignalTiming());
    }
}
