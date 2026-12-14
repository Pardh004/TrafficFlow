package com.trafficflow.ui;

import com.trafficflow.model.VehicleSnapshot;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Dedicated top-down vehicle renderer.
 *
 * <p>The renderer consumes immutable {@link VehicleSnapshot} data and never
 * computes movement. It draws a category-specific silhouette inside the exact
 * visual footprint calculated by the view, so spacing and collision behaviour
 * remain entirely simulation-driven.</p>
 */
final class VehicleRenderer {

    private static final Color OUTLINE = Color.web("#0a0c10");
    private static final Color GLASS = Color.web("#111a24", 0.92);
    private static final Color GLASS_HIGHLIGHT = Color.web("#dce6f2", 0.28);
    private static final Color HEADLIGHT = Color.web("#fff2c2");
    private static final Color TAILLIGHT = Color.web("#b3282d");
    private static final Color TIRE = Color.web("#080a0d");
    private static final Color TRIM = Color.web("#1a1d23", 0.55);

    private static final Color[] COMPACT_COLORS = {
            Color.web("#4fa99a"), Color.web("#d99b4a"), Color.web("#cf6d77"),
            Color.web("#6f93c9"), Color.web("#9b7ac9"), Color.web("#b9b94f")
    };
    private static final Color[] SEDAN_COLORS = {
            Color.web("#c9d0da"), Color.web("#48586b"), Color.web("#e6e8ec"),
            Color.web("#333a44"), Color.web("#7d8b9e"), Color.web("#8c5151")
    };
    private static final Color[] SUV_COLORS = {
            Color.web("#33413a"), Color.web("#3d4148"), Color.web("#5b423c"),
            Color.web("#46596b"), Color.web("#6c7078")
    };
    private static final Color[] BUS_COLORS = {
            Color.web("#d9a62e"), Color.web("#3f6fa8"), Color.web("#b84a3a")
    };
    private static final Color[] TRUCK_CAB_COLORS = {
            Color.web("#3d4a5a"), Color.web("#7a3f3f"), Color.web("#2f4a3d"),
            Color.web("#cfd3d8"), Color.web("#54606f")
    };
    private static final Color[] TRUCK_CARGO_COLORS = {
            Color.web("#c4c9d1"), Color.web("#9a7a54"), Color.web("#5f6f7f"),
            Color.web("#b7bcc4"), Color.web("#8a8f98")
    };

    private final Map<Integer, BrakeState> brakeStates = new HashMap<>();

    void renderEmergency(GraphicsContext gc, VehicleSnapshot vehicle, VehicleVisualType type,
                         double centerX, double centerY, double length, double width,
                         double rotation, double scale, double simulationTime) {
        gc.save();
        gc.translate(centerX, centerY);
        gc.rotate(rotation);

        double left = -length / 2.0;
        double top = -width / 2.0;
        double phase = simulationTime - Math.floor(simulationTime);
        boolean redOn = phase < 0.16 || (phase >= 0.26 && phase < 0.42);
        boolean blueOn = (phase >= 0.52 && phase < 0.68) || (phase >= 0.78 && phase < 0.94);
        double brake = brakeLevel(vehicle, simulationTime);

        drawShadow(gc, left, top, length, width,
                type == VehicleVisualType.FIRE_TRUCK ? VehicleVisualType.TRUCK : type, scale);
        int axles = (type == VehicleVisualType.FIRE_TRUCK) ? 3 : 2;
        drawEmergencyWheels(gc, left, top, length, width, axles, scale);

        switch (type) {
            case AMBULANCE -> drawAmbulance(gc, left, top, length, width, scale, redOn, blueOn);
            case FIRE_TRUCK -> drawFireTruck(gc, left, top, length, width, scale, redOn, blueOn);
            case POLICE -> drawPolice(gc, left, top, length, width, scale, redOn, blueOn);
            default -> {
            }
        }

        drawEmergencyLights(gc, left, top, length, width, scale, brake);
        gc.restore();
    }

    void renderNormal(GraphicsContext gc, VehicleSnapshot vehicle, VehicleVisualType type,
                      double centerX, double centerY, double length, double width,
                      double rotation, double scale, double simulationTime) {
        Color body = bodyColor(vehicle, type);
        Color cargo = cargoColor(vehicle);
        double brake = brakeLevel(vehicle, simulationTime);

        gc.save();
        gc.translate(centerX, centerY);
        gc.rotate(rotation);

        double left = -length / 2.0;
        double top = -width / 2.0;

        drawShadow(gc, left, top, length, width, type, scale);
        drawWheels(gc, left, top, length, width, type, scale);
        drawBody(gc, left, top, length, width, type, body, cargo, scale);
        drawWindows(gc, left, top, length, width, type, scale);
        drawDetails(gc, left, top, length, width, type, body, cargo, scale);
        drawLights(gc, left, top, length, width, scale, brake);

        gc.restore();
    }

    /**
     * Drops light-state entries for vehicles that have left the intersection.
     */
    void retainVehicles(Set<Integer> activeVehicleIds) {
        brakeStates.keySet().removeIf(id -> !activeVehicleIds.contains(id));
    }

    private double brakeLevel(VehicleSnapshot vehicle, double simulationTime) {
        BrakeState state = brakeStates.computeIfAbsent(vehicle.id(),
                id -> new BrakeState(simulationTime));
        double target = vehicle.isStopped() ? 1.0 : 0.0;

        double elapsed = simulationTime - state.lastTime;
        if (elapsed > 0.0) {
            // Ease toward the target in simulation time so pause freezes the
            // transition and higher simulation speeds do not change the feel.
            double blend = 1.0 - Math.exp(-elapsed / 0.16);
            state.level += (target - state.level) * blend;
            state.lastTime = simulationTime;
        } else if (state.level == 0.0) {
            state.level = target;
        }
        return Math.max(0.0, Math.min(1.0, state.level));
    }

    private static final class BrakeState {
        private double level;
        private double lastTime;

        private BrakeState(double lastTime) {
            this.lastTime = lastTime;
        }
    }

    private void drawShadow(GraphicsContext gc, double left, double top,
                            double length, double width, VehicleVisualType type,
                            double scale) {
        gc.save();
        gc.translate(1.3 * scale, 1.7 * scale);
        gc.setFill(Color.color(0, 0, 0, 0.30));

        if (type == VehicleVisualType.TRUCK) {
            gc.fillRoundRect(left + length * 0.02, top, length * 0.66,
                    width, 2.0 * scale, 2.0 * scale);
            gc.fillRoundRect(left + length * 0.68, top, length * 0.30,
                    width, 3.5 * scale, 3.5 * scale);
        } else {
            double arc = arcFor(type, scale);
            gc.fillRoundRect(left, top, length, width, arc, arc);
        }
        gc.restore();
    }

    private void drawWheels(GraphicsContext gc, double left, double top,
                            double length, double width, VehicleVisualType type,
                            double scale) {
        int axles = (type == VehicleVisualType.BUS || type == VehicleVisualType.TRUCK) ? 3 : 2;
        double[] axlePositions = switch (axles) {
            case 3 -> new double[]{0.18, 0.48, 0.80};
            default -> new double[]{0.22, 0.76};
        };

        double wheelLength = Math.max(2.0, length * 0.13);
        double wheelWidth = Math.max(1.2, width * 0.17);
        gc.setFill(TIRE);
        for (double axle : axlePositions) {
            double x = left + length * axle - wheelLength / 2.0;
            gc.fillRoundRect(x, top - wheelWidth * 0.42, wheelLength, wheelWidth,
                    0.8 * scale, 0.8 * scale);
            gc.fillRoundRect(x, top + width - wheelWidth * 0.58, wheelLength, wheelWidth,
                    0.8 * scale, 0.8 * scale);
        }
    }

    private void drawBody(GraphicsContext gc, double left, double top,
                          double length, double width, VehicleVisualType type,
                          Color body, Color cargo, double scale) {
        double arc = arcFor(type, scale);
        gc.setStroke(OUTLINE);
        gc.setLineWidth(Math.max(0.5, 0.75 * scale));

        if (type == VehicleVisualType.TRUCK) {
            // Cargo box behind the cab
            gc.setFill(cargo);
            gc.fillRoundRect(left + length * 0.02, top, length * 0.66, width,
                    1.6 * scale, 1.6 * scale);
            gc.strokeRoundRect(left + length * 0.02, top, length * 0.66, width,
                    1.6 * scale, 1.6 * scale);

            // Cab at the front (+x)
            gc.setFill(body);
            gc.fillRoundRect(left + length * 0.68, top, length * 0.30, width,
                    3.5 * scale, 3.5 * scale);
            gc.strokeRoundRect(left + length * 0.68, top, length * 0.30, width,
                    3.5 * scale, 3.5 * scale);
            return;
        }

        gc.setFill(body);
        gc.fillRoundRect(left, top, length, width, arc, arc);
        gc.strokeRoundRect(left, top, length, width, arc, arc);

        if (type == VehicleVisualType.SUV) {
            // Slightly darker lower cladding makes SUVs read as taller vehicles.
            gc.setFill(Color.color(0, 0, 0, 0.16));
            gc.fillRect(left + length * 0.06, top + width * 0.72,
                    length * 0.88, width * 0.22);
        } else if (type == VehicleVisualType.BUS) {
            gc.setFill(Color.color(1, 1, 1, 0.10));
            gc.fillRect(left + length * 0.05, top + width * 0.08,
                    length * 0.90, width * 0.10);
        }
    }

    private void drawWindows(GraphicsContext gc, double left, double top,
                             double length, double width, VehicleVisualType type,
                             double scale) {
        gc.setFill(GLASS);

        switch (type) {
            case BUS -> {
                double inset = width * 0.12;
                gc.fillRoundRect(left + length * 0.14, top + inset,
                        length * 0.70, width * 0.18, 1.0 * scale, 1.0 * scale);
                gc.fillRoundRect(left + length * 0.14, top + width - inset - width * 0.18,
                        length * 0.70, width * 0.18, 1.0 * scale, 1.0 * scale);
                gc.fillRoundRect(left + length * 0.78, top + width * 0.18,
                        length * 0.14, width * 0.64, 1.5 * scale, 1.5 * scale);
            }
            case TRUCK -> {
                gc.fillRoundRect(left + length * 0.73, top + width * 0.18,
                        length * 0.16, width * 0.64, 1.5 * scale, 1.5 * scale);
            }
            case SUV -> {
                gc.fillRoundRect(left + length * 0.14, top + width * 0.18,
                        length * 0.14, width * 0.64, 1.8 * scale, 1.8 * scale);
                gc.fillRoundRect(left + length * 0.36, top + width * 0.14,
                        length * 0.38, width * 0.72, 2.0 * scale, 2.0 * scale);
            }
            default -> {
                gc.fillRoundRect(left + length * 0.10, top + width * 0.20,
                        length * 0.13, width * 0.60, 1.6 * scale, 1.6 * scale);
                gc.fillRoundRect(left + length * 0.38, top + width * 0.16,
                        length * 0.32, width * 0.68, 2.0 * scale, 2.0 * scale);
            }
        }

        // A single glass highlight keeps the cabin from reading as a flat block.
        gc.setFill(GLASS_HIGHLIGHT);
        if (type == VehicleVisualType.BUS) {
            gc.fillRect(left + length * 0.16, top + width * 0.15,
                    length * 0.66, Math.max(0.5, 0.6 * scale));
        } else if (type == VehicleVisualType.TRUCK) {
            gc.fillRect(left + length * 0.75, top + width * 0.22,
                    length * 0.12, Math.max(0.5, 0.6 * scale));
        } else {
            gc.fillRect(left + length * 0.41, top + width * 0.19,
                    length * 0.24, Math.max(0.5, 0.6 * scale));
        }
    }

    private void drawDetails(GraphicsContext gc, double left, double top,
                             double length, double width, VehicleVisualType type,
                             Color body, Color cargo, double scale) {
        gc.setStroke(TRIM);
        gc.setLineWidth(Math.max(0.5, 0.7 * scale));
        gc.setLineCap(StrokeLineCap.ROUND);

        switch (type) {
            case BUS -> {
                // Roof equipment and a destination board.
                gc.setFill(Color.web("#20252d"));
                gc.fillRoundRect(left + length * 0.34, top + width * 0.30,
                        length * 0.22, width * 0.40, 1.2 * scale, 1.2 * scale);
                gc.setFill(Color.web("#e9dfb8", 0.8));
                gc.fillRect(left + length * 0.80, top + width * 0.26,
                        length * 0.09, width * 0.48);
                // Window pillars
                gc.setStroke(Color.web("#0d1116", 0.55));
                for (double p = 0.24; p < 0.80; p += 0.14) {
                    gc.strokeLine(left + length * p, top + width * 0.12,
                            left + length * p, top + width * 0.34);
                    gc.strokeLine(left + length * p, top + width * 0.66,
                            left + length * p, top + width * 0.88);
                }
            }
            case TRUCK -> {
                // Cargo ribs and cab separation.
                gc.setStroke(Color.color(0, 0, 0, 0.20));
                for (double p = 0.10; p < 0.64; p += 0.10) {
                    gc.strokeLine(left + length * p, top + width * 0.08,
                            left + length * p, top + width * 0.92);
                }
                gc.setStroke(Color.web("#0d1116", 0.65));
                gc.setLineWidth(Math.max(0.8, 1.0 * scale));
                gc.strokeLine(left + length * 0.68, top + width * 0.06,
                        left + length * 0.68, top + width * 0.94);
            }
            case SUV -> {
                // Roof rails
                gc.setStroke(Color.web("#aeb6c1", 0.38));
                gc.setLineWidth(Math.max(0.5, 0.8 * scale));
                gc.strokeLine(left + length * 0.20, top + width * 0.10,
                        left + length * 0.76, top + width * 0.10);
                gc.strokeLine(left + length * 0.20, top + width * 0.90,
                        left + length * 0.76, top + width * 0.90);
            }
            default -> {
                // Hood and trunk shut-lines
                gc.strokeLine(left + length * 0.24, top + width * 0.16,
                        left + length * 0.24, top + width * 0.84);
                gc.strokeLine(left + length * 0.78, top + width * 0.16,
                        left + length * 0.78, top + width * 0.84);
            }
        }

        // Side mirrors for passenger vehicles.
        if (type != VehicleVisualType.BUS && type != VehicleVisualType.TRUCK) {
            gc.setFill(body);
            gc.fillRoundRect(left + length * 0.58, top - width * 0.12,
                    length * 0.09, width * 0.18, 0.8 * scale, 0.8 * scale);
            gc.fillRoundRect(left + length * 0.58, top + width * 0.94,
                    length * 0.09, width * 0.18, 0.8 * scale, 0.8 * scale);
        }
    }

    private void drawLights(GraphicsContext gc, double left, double top,
                            double length, double width, double scale, double brake) {
        double lightWidth = Math.max(1.2, length * 0.07);
        double lightHeight = Math.max(0.9, width * 0.16);

        // Headlights at the front (+x) with a faint warm spill.
        gc.setFill(Color.web("#fff2c2", 0.10));
        gc.fillOval(left + length * 0.86, top + width * 0.01,
                length * 0.20, width * 0.42);
        gc.fillOval(left + length * 0.86, top + width * 0.57,
                length * 0.20, width * 0.42);
        gc.setFill(HEADLIGHT);
        gc.fillRoundRect(left + length * 0.91, top + width * 0.07,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
        gc.fillRoundRect(left + length * 0.91, top + width * 0.77,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);

        // Tail lights at the rear (-x); brighten smoothly while braking.
        if (brake > 0.01) {
            gc.setFill(Color.web("#ff3b30", 0.22 * brake));
            gc.fillOval(left - length * 0.03, top + width * 0.01,
                    lightWidth * 2.2, lightHeight * 3.4);
            gc.fillOval(left - length * 0.03, top + width * 0.64,
                    lightWidth * 2.2, lightHeight * 3.4);
        }
        gc.setFill(TAILLIGHT.interpolate(Color.web("#ff453a"), brake));
        gc.fillRoundRect(left + length * 0.015, top + width * 0.07,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
        gc.fillRoundRect(left + length * 0.015, top + width * 0.77,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
    }

    private void drawEmergencyWheels(GraphicsContext gc, double left, double top,
                                     double length, double width, int axles,
                                     double scale) {
        double[] axlePositions = switch (axles) {
            case 3 -> new double[]{0.16, 0.46, 0.78};
            default -> new double[]{0.22, 0.76};
        };
        double wheelLength = Math.max(2.0, length * 0.12);
        double wheelWidth = Math.max(1.3, width * 0.17);
        gc.setFill(TIRE);
        for (double axle : axlePositions) {
            double x = left + length * axle - wheelLength / 2.0;
            gc.fillRoundRect(x, top - wheelWidth * 0.45, wheelLength, wheelWidth,
                    0.8 * scale, 0.8 * scale);
            gc.fillRoundRect(x, top + width - wheelWidth * 0.55, wheelLength, wheelWidth,
                    0.8 * scale, 0.8 * scale);
        }
    }

    private void drawAmbulance(GraphicsContext gc, double left, double top,
                               double length, double width, double scale,
                               boolean redOn, boolean blueOn) {
        Color white = Color.web("#f3f5f8");
        Color red = Color.web("#e0362f");

        // Main box body and cab
        gc.setFill(white);
        gc.fillRoundRect(left + length * 0.04, top + width * 0.03,
                length * 0.68, width * 0.94, 2.4 * scale, 2.4 * scale);
        gc.fillRoundRect(left + length * 0.68, top + width * 0.08,
                length * 0.29, width * 0.84, 3.2 * scale, 3.2 * scale);
        gc.setStroke(OUTLINE);
        gc.setLineWidth(Math.max(0.6, 0.8 * scale));
        gc.strokeRoundRect(left + length * 0.04, top + width * 0.03,
                length * 0.93, width * 0.94, 3.0 * scale, 3.0 * scale);

        // Red side stripe and roof cross
        gc.setFill(red);
        gc.fillRect(left + length * 0.07, top + width * 0.42,
                length * 0.86, Math.max(1.2, width * 0.14));
        double crossX = left + length * 0.34;
        double crossY = top + width * 0.36;
        gc.fillRect(crossX, crossY, length * 0.08, width * 0.28);
        gc.fillRect(crossX - length * 0.04, crossY + width * 0.08,
                length * 0.16, width * 0.10);

        // Cab glass
        gc.setFill(GLASS);
        gc.fillRoundRect(left + length * 0.73, top + width * 0.19,
                length * 0.15, width * 0.62, 1.5 * scale, 1.5 * scale);
        gc.fillRect(left + length * 0.12, top + width * 0.12,
                length * 0.44, width * 0.09);
        gc.fillRect(left + length * 0.12, top + width * 0.79,
                length * 0.44, width * 0.09);

        drawLightBar(gc, left + length * 0.55, top + width * 0.24,
                length * 0.13, width * 0.52,
                Color.web("#ff3b30"), Color.web("#2f6bff"),
                redOn, blueOn, scale);
    }

    private void drawFireTruck(GraphicsContext gc, double left, double top,
                               double length, double width, double scale,
                               boolean redOn, boolean blueOn) {
        Color red = Color.web("#d92b2b");
        Color darkRed = Color.web("#a61f1f");
        Color yellow = Color.web("#ffd60a");

        // Rear apparatus body, then cab
        gc.setFill(darkRed);
        gc.fillRoundRect(left + length * 0.03, top, length * 0.64, width,
                1.6 * scale, 1.6 * scale);
        gc.setFill(red);
        gc.fillRoundRect(left + length * 0.65, top + width * 0.04,
                length * 0.33, width * 0.92, 3.0 * scale, 3.0 * scale);
        gc.setStroke(OUTLINE);
        gc.setLineWidth(Math.max(0.6, 0.8 * scale));
        gc.strokeRoundRect(left + length * 0.03, top, length * 0.95, width,
                2.4 * scale, 2.4 * scale);

        // Yellow visibility stripe
        gc.setFill(yellow);
        gc.fillRect(left + length * 0.06, top + width * 0.43,
                length * 0.86, Math.max(1.2, width * 0.12));

        // Roof ladder
        gc.setStroke(Color.web("#c9ced6", 0.9));
        gc.setLineWidth(Math.max(0.5, 0.8 * scale));
        double ladderTop = top + width * 0.20;
        double ladderBottom = top + width * 0.36;
        gc.strokeLine(left + length * 0.10, ladderTop,
                left + length * 0.60, ladderTop);
        gc.strokeLine(left + length * 0.10, ladderBottom,
                left + length * 0.60, ladderBottom);
        for (double rung = 0.14; rung < 0.60; rung += 0.07) {
            gc.strokeLine(left + length * rung, ladderTop,
                    left + length * rung, ladderBottom);
        }

        // Cab glass
        gc.setFill(GLASS);
        gc.fillRoundRect(left + length * 0.70, top + width * 0.18,
                length * 0.15, width * 0.64, 1.5 * scale, 1.5 * scale);
        gc.fillRect(left + length * 0.67, top + width * 0.12,
                length * 0.08, width * 0.14);
        gc.fillRect(left + length * 0.67, top + width * 0.74,
                length * 0.08, width * 0.14);

        // White cab roof panel
        gc.setFill(Color.web("#e8eaee", 0.85));
        gc.fillRect(left + length * 0.86, top + width * 0.30,
                length * 0.08, width * 0.40);

        drawLightBar(gc, left + length * 0.76, top + width * 0.26,
                length * 0.12, width * 0.48,
                Color.web("#ff3b30"), Color.web("#f5f7fa"),
                redOn, blueOn, scale);
    }

    private void drawPolice(GraphicsContext gc, double left, double top,
                            double length, double width, double scale,
                            boolean redOn, boolean blueOn) {
        Color body = Color.web("#1f3b66");
        Color white = Color.web("#eef1f5");

        gc.setFill(body);
        gc.fillRoundRect(left, top, length, width, 3.4 * scale, 3.4 * scale);
        gc.setStroke(OUTLINE);
        gc.setLineWidth(Math.max(0.6, 0.8 * scale));
        gc.strokeRoundRect(left, top, length, width, 3.4 * scale, 3.4 * scale);

        // White doors and roof panel
        gc.setFill(white);
        gc.fillRect(left + length * 0.30, top + width * 0.05,
                length * 0.26, width * 0.14);
        gc.fillRect(left + length * 0.30, top + width * 0.81,
                length * 0.26, width * 0.14);
        gc.setFill(Color.web("#eef1f5", 0.82));
        gc.fillRoundRect(left + length * 0.36, top + width * 0.28,
                length * 0.26, width * 0.44, 1.5 * scale, 1.5 * scale);

        // Glass
        gc.setFill(GLASS);
        gc.fillRoundRect(left + length * 0.10, top + width * 0.20,
                length * 0.13, width * 0.60, 1.6 * scale, 1.6 * scale);
        gc.fillRoundRect(left + length * 0.56, top + width * 0.15,
                length * 0.28, width * 0.70, 2.0 * scale, 2.0 * scale);

        // Push bar at the front
        gc.setStroke(Color.web("#8d95a2", 0.9));
        gc.setLineWidth(Math.max(0.5, 0.8 * scale));
        gc.strokeLine(left + length * 0.965, top + width * 0.18,
                left + length * 0.965, top + width * 0.82);
        gc.strokeLine(left + length * 0.93, top + width * 0.10,
                left + length * 0.93, top + width * 0.90);

        // Antenna
        gc.setStroke(Color.web("#0b0d10", 0.9));
        gc.setLineWidth(Math.max(0.4, 0.6 * scale));
        gc.strokeLine(left + length * 0.50, top + width * 0.30,
                left + length * 0.44, top - width * 0.18);

        drawLightBar(gc, left + length * 0.40, top + width * 0.27,
                length * 0.16, width * 0.46,
                Color.web("#ff3b30"), Color.web("#2f6bff"),
                redOn, blueOn, scale);
    }

    private void drawLightBar(GraphicsContext gc, double x, double y,
                              double length, double width,
                              Color leftColor, Color rightColor,
                              boolean leftOn, boolean rightOn, double scale) {
        double half = length / 2.0;
        gc.setFill(Color.web("#0b0d10"));
        gc.fillRoundRect(x, y, length, width, 1.0 * scale, 1.0 * scale);

        if (leftOn) {
            gc.setFill(Color.web("#ffffff", 0.10));
            gc.fillOval(x - 2.5 * scale, y - 2.0 * scale,
                    length + 5.0 * scale, width + 4.0 * scale);
        }
        if (rightOn) {
            gc.setFill(Color.web("#ffffff", 0.08));
            gc.fillOval(x - 2.0 * scale, y - 2.0 * scale,
                    length + 4.0 * scale, width + 4.0 * scale);
        }

        gc.setFill(leftOn ? leftColor : leftColor.deriveColor(0, 0.65, 0.45, 1.0));
        gc.fillRoundRect(x + 0.4 * scale, y + 0.5 * scale,
                half - 0.8 * scale, width - 1.0 * scale,
                0.6 * scale, 0.6 * scale);

        gc.setFill(rightOn ? rightColor : rightColor.deriveColor(0, 0.65, 0.45, 1.0));
        gc.fillRoundRect(x + half + 0.4 * scale, y + 0.5 * scale,
                half - 0.8 * scale, width - 1.0 * scale,
                0.6 * scale, 0.6 * scale);
    }

    private void drawEmergencyLights(GraphicsContext gc, double left, double top,
                                     double length, double width, double scale,
                                     double brake) {
        double lightWidth = Math.max(1.3, length * 0.07);
        double lightHeight = Math.max(1.0, width * 0.17);

        gc.setFill(Color.web("#fff2c2", 0.10));
        gc.fillOval(left + length * 0.86, top, length * 0.20, width * 0.40);
        gc.fillOval(left + length * 0.86, top + width * 0.60, length * 0.20, width * 0.40);
        gc.setFill(HEADLIGHT);
        gc.fillRoundRect(left + length * 0.92, top + width * 0.06,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
        gc.fillRoundRect(left + length * 0.92, top + width * 0.77,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);

        if (brake > 0.01) {
            gc.setFill(Color.web("#ff3b30", 0.25 * brake));
            gc.fillOval(left - 1.5 * scale, top + width * 0.02,
                    lightWidth + 3.0 * scale, lightHeight * 3.0);
            gc.fillOval(left - 1.5 * scale, top + width * 0.64,
                    lightWidth + 3.0 * scale, lightHeight * 3.0);
        }
        gc.setFill(TAILLIGHT.interpolate(Color.web("#ff453a"), brake));
        gc.fillRoundRect(left + length * 0.012, top + width * 0.06,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
        gc.fillRoundRect(left + length * 0.012, top + width * 0.77,
                lightWidth, lightHeight, 0.8 * scale, 0.8 * scale);
    }

    private static double arcFor(VehicleVisualType type, double scale) {
        return switch (type) {
            case COMPACT -> 4.5 * scale;
            case SEDAN -> 3.4 * scale;
            case SUV -> 2.8 * scale;
            case BUS -> 1.8 * scale;
            case TRUCK -> 1.4 * scale;
            default -> 3.0 * scale;
        };
    }

    private static Color bodyColor(VehicleSnapshot vehicle, VehicleVisualType type) {
        int index = Math.floorMod(vehicle.id() * 7 + vehicle.origin().ordinal() * 3, 97);
        return switch (type) {
            case COMPACT -> COMPACT_COLORS[index % COMPACT_COLORS.length];
            case SEDAN -> SEDAN_COLORS[index % SEDAN_COLORS.length];
            case SUV -> SUV_COLORS[index % SUV_COLORS.length];
            case BUS -> BUS_COLORS[index % BUS_COLORS.length];
            case TRUCK -> TRUCK_CAB_COLORS[index % TRUCK_CAB_COLORS.length];
            default -> Color.web("#c9d0da");
        };
    }

    private static Color cargoColor(VehicleSnapshot vehicle) {
        int index = Math.floorMod(vehicle.id() * 11 + vehicle.origin().ordinal() * 5, 89);
        return TRUCK_CARGO_COLORS[index % TRUCK_CARGO_COLORS.length];
    }
}
