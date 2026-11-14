package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the centralised countdown-card layout. Runs headlessly (no JavaFX
 * toolkit) by mirroring the exact signal-head and queue-badge geometry used by
 * {@link IntersectionView}.
 */
public class CountdownLayoutTest {

    private static final double[][] CANVAS_SIZES = {
            {500, 400},
            {700, 500},
            {800, 600},
            {1024, 700},
            {1180, 760},
            {1440, 900},
            {1600, 1000}
    };

    private static double scaleFor(double w, double h) {
        return Math.max(0.65, Math.min(Math.min(w, h) / 700.0, 2.5));
    }

    private static CountdownLayout.Box signalBox(Direction direction, double cx, double cy,
                                                 double hr, double s, double w, double h) {
        double housingWidth = 20.0 * s;
        double housingHeight = 50.0 * s;
        double x;
        double y;
        boolean placeLeft;
        switch (direction) {
            case NORTH -> {
                x = cx - hr - 28 * s;
                y = cy - hr - 38 * s;
                placeLeft = true;
            }
            case SOUTH -> {
                x = cx + hr + 8 * s;
                y = cy + hr + 38 * s - 20 * s;
                placeLeft = false;
            }
            case WEST -> {
                x = cx - hr - 38 * s - 10 * s;
                y = cy + hr + 8 * s;
                placeLeft = true;
            }
            case EAST -> {
                x = cx + hr + 38 * s - 15 * s;
                y = cy - hr - 32 * s;
                placeLeft = false;
            }
            default -> throw new IllegalStateException();
        }
        return CountdownLayout.compute(x, y, housingWidth, housingHeight, placeLeft, s, w, h);
    }

    private static double[] housingRect(Direction direction, double cx, double cy, double hr, double s) {
        double hw = 20 * s;
        double hh = 50 * s;
        double x;
        double y;
        switch (direction) {
            case NORTH -> {
                x = cx - hr - 28 * s;
                y = cy - hr - 38 * s;
            }
            case SOUTH -> {
                x = cx + hr + 8 * s;
                y = cy + hr + 38 * s - 20 * s;
            }
            case WEST -> {
                x = cx - hr - 38 * s - 10 * s;
                y = cy + hr + 8 * s;
            }
            case EAST -> {
                x = cx + hr + 38 * s - 15 * s;
                y = cy - hr - 32 * s;
            }
            default -> throw new IllegalStateException();
        }
        return new double[]{x, y, hw, hh};
    }

    private static CountdownLayout.Box queueBadgeBox(Direction direction, double cx, double cy,
                                                     double hr, double s) {
        double badgeWidth = Math.max(84.0, 90.0 * s);
        double badgeHeight = Math.max(24.0, 26.0 * s);
        double centerX;
        double centerY;
        switch (direction) {
            case NORTH -> {
                centerX = cx + hr * 0.48;
                centerY = cy - hr - 38 * s;
            }
            case SOUTH -> {
                centerX = cx - hr * 0.48;
                centerY = cy + hr + 38 * s;
            }
            case WEST -> {
                centerX = cx - hr - 62 * s;
                centerY = cy - hr * 0.48;
            }
            case EAST -> {
                centerX = cx + hr + 62 * s;
                centerY = cy + hr * 0.48;
            }
            default -> throw new IllegalStateException();
        }
        return new CountdownLayout.Box(centerX - badgeWidth / 2.0, centerY - badgeHeight / 2.0,
                badgeWidth, badgeHeight);
    }

    @Test
    @DisplayName("Countdown cards stay fully on-canvas and clear of signals and queue badges at every size")
    void cardsDoNotOverlapAtAnyWindowSize() {
        for (double[] size : CANVAS_SIZES) {
            double w = size[0];
            double h = size[1];
            double s = scaleFor(w, h);
            double cx = w / 2.0;
            double cy = h / 2.0;
            double hr = 75.0 * s;

            for (Direction direction : Direction.values()) {
                CountdownLayout.Box card = signalBox(direction, cx, cy, hr, s, w, h);
                assertTrue(card.width() > 0 && card.height() > 0);

                boolean within = card.x() >= -1e-6 && card.y() >= -1e-6
                        && card.x() + card.width() <= w + 1e-6
                        && card.y() + card.height() <= h + 1e-6;
                assertTrue(within, "Card must be fully on-canvas for " + direction
                        + " at " + w + "x" + h + " (card=" + card + ")");

                double[] housing = housingRect(direction, cx, cy, hr, s);
                assertFalse(card.intersects(housing[0], housing[1], housing[2], housing[3]),
                        "Card must not overlap the signal housing for " + direction
                                + " at " + w + "x" + h);

                CountdownLayout.Box badge = queueBadgeBox(direction, cx, cy, hr, s);
                assertFalse(card.intersects(badge),
                        "Card must not overlap the queue badge for " + direction
                                + " at " + w + "x" + h + " (card=" + card + ", badge=" + badge + ")");
            }
        }
    }

    @Test
    @DisplayName("West card is placed to the outer left, away from the upper-left West queue badge")
    void westCardAvoidsWestQueueBadge() {
        double w = 1180;
        double h = 760;
        double s = scaleFor(w, h);
        double cx = w / 2.0;
        double cy = h / 2.0;
        double hr = 75.0 * s;

        CountdownLayout.Box westCard = signalBox(Direction.WEST, cx, cy, hr, s, w, h);
        CountdownLayout.Box westBadge = queueBadgeBox(Direction.WEST, cx, cy, hr, s);
        double[] westHousing = housingRect(Direction.WEST, cx, cy, hr, s);

        assertFalse(westCard.intersects(westBadge),
                "West countdown card must not overlap the West queue badge");
        assertFalse(westCard.intersects(westHousing[0], westHousing[1], westHousing[2], westHousing[3]),
                "West countdown card must not overlap the West signal housing");
        assertTrue(westCard.y() > westBadge.y() + westBadge.height(),
                "West card sits below the upper-left queue badge, so the badge stays readable");
    }

    @Test
    @DisplayName("All four cards use the same size and vertical-centre rule")
    void layoutIsConsistentAcrossDirections() {
        double w = 1440;
        double h = 900;
        double s = scaleFor(w, h);
        double cx = w / 2.0;
        double cy = h / 2.0;
        double hr = 75.0 * s;

        Map<Direction, CountdownLayout.Box> cards = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            cards.put(direction, signalBox(direction, cx, cy, hr, s, w, h));
        }

        double expectedWidth = cards.get(Direction.NORTH).width();
        double expectedHeight = cards.get(Direction.NORTH).height();
        for (Direction direction : Direction.values()) {
            assertEquals(expectedWidth, cards.get(direction).width(), 1e-9,
                    "All countdown cards must share the same width");
            assertEquals(expectedHeight, cards.get(direction).height(), 1e-9,
                    "All countdown cards must share the same height");
        }

        // Left-mounted signals (North, West) place their card to the left of the
        // housing; right-mounted signals (South, East) to the right.
        assertTrue(cards.get(Direction.NORTH).x() < cx);
        assertTrue(cards.get(Direction.WEST).x() < cx);
        assertTrue(cards.get(Direction.SOUTH).x() > cx);
        assertTrue(cards.get(Direction.EAST).x() > cx);
    }
}
