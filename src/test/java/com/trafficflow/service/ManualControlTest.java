package com.trafficflow.service;

import com.trafficflow.config.SignalTimingConfig;
import com.trafficflow.controller.AdaptiveController;
import com.trafficflow.model.Direction;
import com.trafficflow.model.Intersection;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ManualControlTest {

    private SignalTimingConfig timing;
    private AdaptiveController adaptive;
    private TrafficManagementService service;
    private Intersection intersection;

    @BeforeEach
    void setUp() {
        timing = SignalTimingConfig.defaults();
        adaptive = new AdaptiveController(timing, 1.0, 0.5, 5.0);
        service = new TrafficManagementService(adaptive, OperatingMode.MANUAL, timing);
        intersection = new Intersection();
    }

    private void addQueued(Direction direction, int count, double wait) {
        for (int i = 0; i < count; i++) {
            Vehicle v = new Vehicle(i + 1, direction, 0.0, 0.0, 4.5);
            v.setPosition(150.0 - i * 8.0);
            v.step(wait);
            intersection.getApproach(direction).insertVehicle(v);
        }
    }

    private void advance(double seconds, double step) {
        for (double t = 0; t < seconds - 1e-9; t += step) {
            service.update(step, intersection);
        }
    }

    private void assertNoConflictingGreens() {
        SignalColor north = service.getSignal(Direction.NORTH);
        SignalColor south = service.getSignal(Direction.SOUTH);
        SignalColor east = service.getSignal(Direction.EAST);
        SignalColor west = service.getSignal(Direction.WEST);

        boolean nsGo = north == SignalColor.GREEN || north == SignalColor.YELLOW;
        boolean ewGo = east == SignalColor.GREEN || east == SignalColor.YELLOW;
        assertFalse(nsGo && ewGo, "Conflicting approaches must never both be green/yellow");
        assertEquals(north, south);
        assertEquals(east, west);
    }

    @Test
    @DisplayName("Manual requests are rejected outside MANUAL mode")
    void manualRequestsRejectedOutsideManualMode() {
        TrafficManagementService adaptiveService =
                new TrafficManagementService(adaptive, OperatingMode.ADAPTIVE, timing);

        assertFalse(adaptiveService.requestManualGreen(Direction.NORTH, 20.0));
        assertFalse(adaptiveService.getHistory().isEmpty());
        ManualRequest last = adaptiveService.getHistory().get(adaptiveService.getHistory().size() - 1);
        assertEquals(ManualRequest.Status.REJECTED, last.status());
    }

    @Test
    @DisplayName("Manual mode holds the current phase with no request, even under opposing demand")
    void manualModeHoldsPhaseWithoutRequest() {
        addQueued(Direction.EAST, 10, 20.0);
        assertEquals(TrafficPhase.NS_GREEN, service.getCurrentPhase());

        advance(40.0, 0.5);

        assertEquals(TrafficPhase.NS_GREEN, service.getCurrentPhase(),
                "Manual mode must not auto-switch despite heavy opposing demand");
    }

    @Test
    @DisplayName("Manual direction request transitions safely and holds green")
    void manualRequestTransitionsSafelyAndHolds() {
        assertTrue(service.requestManualGreen(Direction.EAST, 20.0));

        // Advance through the safe transition; verify invariant every step.
        for (int i = 0; i < 200; i++) {
            service.update(0.1, intersection);
            assertNoConflictingGreens();
        }

        assertEquals(TrafficPhase.EW_GREEN, service.getCurrentPhase(),
                "Manual request must eventually serve the requested corridor");
        assertTrue(service.getSignal(Direction.EAST) == SignalColor.GREEN);
        assertTrue(service.getSignal(Direction.WEST) == SignalColor.GREEN);
        assertTrue(service.getSignal(Direction.NORTH) == SignalColor.RED);
    }

    @Test
    @DisplayName("All four directions can be requested in manual mode")
    void allFourDirectionsSupported() {
        for (Direction direction : Direction.values()) {
            TrafficManagementService fresh = new TrafficManagementService(
                    new AdaptiveController(timing, 1.0, 0.5, 5.0), OperatingMode.MANUAL, timing);
            Intersection freshIntersection = new Intersection();

            assertTrue(fresh.requestManualGreen(direction, 10.0), "Request for " + direction + " must be accepted");
            for (int i = 0; i < 100; i++) {
                fresh.update(0.1, freshIntersection);
                SignalColor target = fresh.getSignal(direction);
                assertTrue(target == SignalColor.GREEN || target == SignalColor.YELLOW
                                || fresh.isInTransition(),
                        "Requested direction " + direction + " must be served or transitioning");
            }
        }
    }

    @Test
    @DisplayName("Requests that cannot execute immediately are queued and applied in order")
    void requestsAreQueuedAndAppliedInOrder() {
        assertTrue(service.requestManualGreen(Direction.NORTH, timing.getMinGreenDuration()));
        assertTrue(service.requestManualGreen(Direction.EAST, timing.getMinGreenDuration()));

        // Second request must be waiting behind the first.
        assertEquals(1, service.getPendingRequestCount());

        // Run long enough for the first (10s) plus transition plus second to start.
        advance(25.0, 0.1);

        long applied = service.getHistory().stream()
                .filter(r -> r.status() == ManualRequest.Status.APPLIED)
                .count();
        assertTrue(applied >= 2, "Both queued requests should be applied over time; applied=" + applied);
    }

    @Test
    @DisplayName("Invalid manual durations are rejected")
    void invalidDurationsRejected() {
        assertFalse(service.requestManualGreen(Direction.NORTH, 0.0));
        assertFalse(service.requestManualGreen(Direction.NORTH, -5.0));
        assertFalse(service.requestManualGreen(Direction.NORTH, Double.NaN));
        assertFalse(service.requestManualGreen(Direction.NORTH, Double.POSITIVE_INFINITY));
    }

    @Test
    @DisplayName("Requested duration is clamped to safe configured limits")
    void requestedDurationClampedToSafeLimits() {
        assertTrue(service.requestManualGreen(Direction.SOUTH, 1000.0));
        ManualRequest queuedHigh = service.getHistory().get(service.getHistory().size() - 1);
        assertEquals(timing.getMaxGreenDuration(), queuedHigh.requestedDuration(), 1e-9);

        TrafficManagementService fresh = new TrafficManagementService(
                new AdaptiveController(timing, 1.0, 0.5, 5.0), OperatingMode.MANUAL, timing);
        assertTrue(fresh.requestManualGreen(Direction.SOUTH, 0.5));
        ManualRequest queuedLow = fresh.getHistory().get(fresh.getHistory().size() - 1);
        assertEquals(timing.getMinGreenDuration(), queuedLow.requestedDuration(), 1e-9);
    }

    @Test
    @DisplayName("Returning to adaptive mode resumes automatic operation")
    void returnToAdaptiveResumesAutomaticOperation() {
        // Hold in manual mode while opposing demand builds.
        addQueued(Direction.EAST, 12, 0.0);
        advance(10.0, 0.5);
        assertEquals(TrafficPhase.NS_GREEN, service.getCurrentPhase());

        service.returnToAdaptive();
        assertEquals(OperatingMode.ADAPTIVE, service.getOperatingMode());
        assertTrue(service.isAutoAdvanceEnabled());

        // Adaptive must now respond to the opposing demand and switch.
        advance(20.0, 0.5);
        assertNotEquals(TrafficPhase.NS_GREEN, service.getCurrentPhase(),
                "Adaptive mode must resume demand-driven switching after leaving manual mode");
    }

    @Test
    @DisplayName("Manual request lifecycle is recorded in history")
    void manualRequestHistoryRecorded() {
        assertTrue(service.requestManualGreen(Direction.WEST, 12.0));
        assertFalse(service.getHistory().isEmpty());

        ManualRequest first = service.getHistory().get(0);
        assertEquals(Direction.WEST, first.direction());
        assertEquals(TrafficPhase.EW_GREEN, first.targetPhase());

        advance(30.0, 0.1);
        assertTrue(service.getHistory().stream()
                        .anyMatch(r -> r.status() == ManualRequest.Status.COMPLETED),
                "Completed manual request must be recorded");
    }
}
