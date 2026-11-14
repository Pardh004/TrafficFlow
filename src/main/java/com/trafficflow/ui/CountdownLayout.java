package com.trafficflow.ui;

/**
 * Centralised geometry for the four signal countdown cards.
 *
 * <p>This class contains no JavaFX dependencies so the layout can be unit-tested
 * headlessly at different canvas sizes. The card is always placed on the outer
 * side of its signal housing (left for left-mounted signals, right for
 * right-mounted signals), vertically centred on the housing, and clamped so the
 * full background and border remain on-canvas.</p>
 */
final class CountdownLayout {

    private CountdownLayout() {
    }

    /**
     * An axis-aligned rectangle in canvas coordinates.
     */
    record Box(double x, double y, double width, double height) {

        boolean withinCanvas(double canvasWidth, double canvasHeight) {
            double eps = 1e-6;
            return x >= -eps && y >= -eps
                    && x + width <= canvasWidth + eps
                    && y + height <= canvasHeight + eps;
        }

        boolean intersects(Box other) {
            return intersects(other.x, other.y, other.width, other.height);
        }

        boolean intersects(double otherX, double otherY, double otherWidth, double otherHeight) {
            return x < otherX + otherWidth && otherX < x + width
                    && y < otherY + otherHeight && otherY < y + height;
        }
    }

    /**
     * Computes the countdown card rectangle for a signal head.
     *
     * @param signalX        signal housing left edge
     * @param signalY        signal housing top edge
     * @param housingWidth   signal housing width
     * @param housingHeight  signal housing height
     * @param placeLeft      true to place the card on the left of the housing
     * @param scale          rendering scale factor
     * @param canvasWidth    canvas width
     * @param canvasHeight   canvas height
     * @return card rectangle fully inside the canvas
     */
    static Box compute(double signalX, double signalY,
                       double housingWidth, double housingHeight,
                       boolean placeLeft, double scale,
                       double canvasWidth, double canvasHeight) {
        double boxWidth = Math.max(54.0, 60.0 * scale);
        double boxHeight = Math.max(30.0, 34.0 * scale);
        double gap = 10.0 * scale;
        double margin = 6.0 * scale;

        double x = placeLeft
                ? signalX - gap - boxWidth
                : signalX + housingWidth + gap;
        double y = signalY + (housingHeight - boxHeight) / 2.0;

        x = clamp(x, margin, canvasWidth - boxWidth - margin);
        y = clamp(y, margin, canvasHeight - boxHeight - margin);
        return new Box(x, y, boxWidth, boxHeight);
    }

    static double clamp(double value, double min, double max) {
        double upper = Math.max(min, max);
        return Math.min(Math.max(value, min), upper);
    }
}
