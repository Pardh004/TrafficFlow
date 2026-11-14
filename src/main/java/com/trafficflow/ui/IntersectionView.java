package com.trafficflow.ui;

import com.trafficflow.model.Direction;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.SignalStatus;
import com.trafficflow.model.SimulationSnapshot;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.model.VehicleSnapshot;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.EnumMap;
import java.util.Map;

/**
 * High-performance, scalable 2D top-down visualization of the four-way intersection.
 *
 * <p>The view is split into two canvases: a cached road layer that is only redrawn
 * when the available size changes, and a live overlay for vehicles, signal heads
 * and queue indicators. All simulation state arrives through immutable snapshots;
 * the view never mutates the engine.</p>
 */
public class IntersectionView extends Pane {

    private final Canvas roadCanvas = new Canvas();
    private final Canvas overlayCanvas = new Canvas();
    private final VehicleRenderer vehicleRenderer = new VehicleRenderer();

    private final Map<Direction, SignalColor> currentSignals = new EnumMap<>(Direction.class);
    private TrafficPhase currentPhase = TrafficPhase.ALL_RED;
    private Map<Direction, java.util.List<VehicleSnapshot>> currentVehicles = new EnumMap<>(Direction.class);
    // Live queue counts copied from the latest immutable simulation snapshot.
    private final Map<Direction, Integer> currentQueues = new EnumMap<>(Direction.class);
    // Live signal countdown status copied from the enriched snapshot.
    private final Map<Direction, SignalStatus> currentStatuses = new EnumMap<>(Direction.class);

    private double currentSimTime = 0.0;
    private boolean roadDirty = true;
    private double renderedWidth = -1;
    private double renderedHeight = -1;

    public IntersectionView() {
        getChildren().addAll(roadCanvas, overlayCanvas);

        // Bind canvas dimensions to the pane for automatic responsive resizing.
        roadCanvas.widthProperty().bind(widthProperty());
        roadCanvas.heightProperty().bind(heightProperty());
        overlayCanvas.widthProperty().bind(widthProperty());
        overlayCanvas.heightProperty().bind(heightProperty());

        widthProperty().addListener((obs, oldVal, newVal) -> {
            roadDirty = true;
            draw();
        });
        heightProperty().addListener((obs, oldVal, newVal) -> {
            roadDirty = true;
            draw();
        });

        // Default initial signals
        for (Direction dir : Direction.values()) {
            currentSignals.put(dir, SignalColor.RED);
            currentQueues.put(dir, 0);
        }
    }

    /**
     * Updates signal heads, countdowns and intersection state from an enriched
     * TrafficSnapshot. This is the primary UI entry point.
     *
     * @param snapshot current immutable traffic snapshot
     */
    public void updateSnapshot(TrafficSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        applyRawSnapshot(snapshot.simulation());
        currentStatuses.clear();
        currentStatuses.putAll(snapshot.signalStatuses());
        draw();
    }

    /**
     * Updates from a raw SimulationSnapshot (no countdown data).
     *
     * @param snapshot raw immutable simulation snapshot
     */
    public void updateSnapshot(SimulationSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        applyRawSnapshot(snapshot);
        currentStatuses.clear();
        draw();
    }

    private void applyRawSnapshot(SimulationSnapshot snapshot) {
        this.currentPhase = snapshot.currentPhase();
        this.currentSignals.putAll(snapshot.signals());
        this.currentQueues.putAll(snapshot.queueLengths());
        this.currentVehicles = snapshot.activeVehicles();
        this.currentSimTime = snapshot.simulationTime();
    }

    /**
     * Directly updates signal states for testing or standalone display.
     */
    public void updateSignals(Map<Direction, SignalColor> signals, TrafficPhase phase) {
        if (signals != null) {
            this.currentSignals.putAll(signals);
        }
        if (phase != null) {
            this.currentPhase = phase;
        }
        draw();
    }

    private void draw() {
        double w = getWidth();
        double h = getHeight();
        if (w <= 10 || h <= 10) {
            return;
        }

        IntersectionGeometry geometry = IntersectionGeometry.of(w, h);

        if (roadDirty || Math.abs(w - renderedWidth) > 0.01 || Math.abs(h - renderedHeight) > 0.01) {
            GraphicsContext roadGc = roadCanvas.getGraphicsContext2D();
            roadGc.clearRect(0, 0, w, h);
            RoadRenderer.render(roadGc, geometry);
            renderedWidth = w;
            renderedHeight = h;
            roadDirty = false;
        }

        GraphicsContext gc = overlayCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        drawVehicles(gc, geometry);
        drawSignalHeads(gc, geometry);
        drawQueueIndicators(gc, geometry);
    }

    /**
     * Draws vehicles using only immutable snapshots supplied by the simulation engine.
     * Model positions represent the vehicle front measured from the approach entrance.
     */
    private void drawVehicles(GraphicsContext gc, IntersectionGeometry geometry) {
        if (currentVehicles == null || currentVehicles.isEmpty()) {
            vehicleRenderer.retainVehicles(java.util.Set.of());
            return;
        }

        // One pixels-per-metre value for every approach: horizontal and vertical
        // vehicles therefore have exactly the same body dimensions.
        double uniformPixelsPerMeter = geometry.uniformMetersToPixels();

        java.util.Set<Integer> activeVehicleIds = new java.util.HashSet<>();
        for (Direction direction : Direction.values()) {
            java.util.List<VehicleSnapshot> vehicles = currentVehicles.get(direction);
            if (vehicles == null) {
                continue;
            }
            for (VehicleSnapshot vehicle : vehicles) {
                activeVehicleIds.add(vehicle.id());

                // Enlarge the silhouette for legibility, but never beyond the
                // vehicle's own safe queue spacing (simulation stays untouched).
                VehicleVisualSizing.Size visual = VehicleVisualSizing.compute(
                        vehicle, uniformPixelsPerMeter);
                VehiclePlacement.Placed placed = VehiclePlacement.compute(
                        direction, vehicle.position(), visual.length(), geometry);

                if (vehicle.isEmergency()) {
                    vehicleRenderer.renderEmergency(gc, vehicle, VehicleVisualType.of(vehicle),
                            placed.centerX(), placed.centerY(),
                            visual.length(), visual.width(), placed.rotation(),
                            geometry.scale(), currentSimTime);
                } else {
                    vehicleRenderer.renderNormal(gc, vehicle, VehicleVisualType.of(vehicle),
                            placed.centerX(), placed.centerY(),
                            visual.length(), visual.width(), placed.rotation(),
                            geometry.scale(), currentSimTime);
                }
            }
        }
        vehicleRenderer.retainVehicles(activeVehicleIds);
    }

    /**
     * Draws one live queue badge in each canvas corner. Queue values are sourced
     * only from SimulationSnapshot.queueLengths(); the UI does not recalculate
     * them. Corner placement keeps the badges clear of the enlarged vehicles,
     * lane markings, signal heads and countdown cards at every window size.
     */
    private void drawQueueIndicators(GraphicsContext gc, IntersectionGeometry g) {
        double scale = g.scale();
        double margin = Math.max(8.0, 10.0 * scale);
        double badgeWidth = Math.max(84.0, 90.0 * scale);
        double badgeHeight = Math.max(24.0, 26.0 * scale);
        double leftX = margin + badgeWidth / 2.0;
        double rightX = g.width() - margin - badgeWidth / 2.0;
        double topY = margin + badgeHeight / 2.0;
        double bottomY = g.height() - margin - badgeHeight / 2.0;

        drawQueueBadge(gc, leftX, topY,
                "N  Q:" + queueFor(Direction.NORTH) + " A:" + approachingFor(Direction.NORTH), scale);
        drawQueueBadge(gc, rightX, topY,
                "E  Q:" + queueFor(Direction.EAST) + " A:" + approachingFor(Direction.EAST), scale);
        drawQueueBadge(gc, leftX, bottomY,
                "W  Q:" + queueFor(Direction.WEST) + " A:" + approachingFor(Direction.WEST), scale);
        drawQueueBadge(gc, rightX, bottomY,
                "S  Q:" + queueFor(Direction.SOUTH) + " A:" + approachingFor(Direction.SOUTH), scale);
    }

    private int queueFor(Direction direction) {
        return Math.max(0, currentQueues.getOrDefault(direction, 0));
    }

    private int approachingFor(Direction direction) {
        SignalStatus status = currentStatuses.get(direction);
        return (status == null) ? 0 : status.approachingVehicles();
    }

    private void drawQueueBadge(GraphicsContext gc, double centerX, double centerY,
                                String text, double scale) {
        // Keep badges readable even at the minimum supported window size.
        double badgeWidth = Math.max(84.0, 90.0 * scale);
        double badgeHeight = Math.max(24.0, 26.0 * scale);
        double fontSize = Math.max(9.0, 10.5 * scale);
        double x = centerX - badgeWidth / 2.0;
        double y = centerY - badgeHeight / 2.0;

        gc.setFill(Color.web("#171b22", 0.97));
        gc.fillRoundRect(x, y, badgeWidth, badgeHeight, 8.0 * scale, 8.0 * scale);
        gc.setStroke(Color.web("#697386"));
        gc.setLineWidth(Math.max(1.0, scale));
        gc.strokeRoundRect(x, y, badgeWidth, badgeHeight, 8.0 * scale, 8.0 * scale);

        gc.setFill(Color.web("#f0c674"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, fontSize));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText(text, centerX, centerY + fontSize * 0.35);
    }

    private void drawSignalHeads(GraphicsContext gc, IntersectionGeometry g) {
        double offset = 38.0 * g.scale();

        // North Approach Signal (mounted on west curb near stop line)
        drawSignalHead(gc, g, g.cx() - g.halfRoad() - 28 * g.scale(),
                g.cy() - g.halfRoad() - offset,
                currentStatuses.get(Direction.NORTH), Direction.NORTH);
        // South Approach Signal (mounted on east curb near stop line)
        drawSignalHead(gc, g, g.cx() + g.halfRoad() + 8 * g.scale(),
                g.cy() + g.halfRoad() + offset - 20 * g.scale(),
                currentStatuses.get(Direction.SOUTH), Direction.SOUTH);
        // West Approach Signal (mounted on south curb near stop line)
        drawSignalHead(gc, g, g.cx() - g.halfRoad() - offset - 10 * g.scale(),
                g.cy() + g.halfRoad() + 8 * g.scale(),
                currentStatuses.get(Direction.WEST), Direction.WEST);
        // East Approach Signal (mounted on north curb near stop line)
        drawSignalHead(gc, g, g.cx() + g.halfRoad() + offset - 15 * g.scale(),
                g.cy() - g.halfRoad() - 32 * g.scale(),
                currentStatuses.get(Direction.EAST), Direction.EAST);
    }

    private void drawSignalHead(GraphicsContext gc, IntersectionGeometry g, double x, double y,
                                SignalStatus status, Direction direction) {
        double scale = g.scale();
        SignalColor color = (status != null) ? status.color() : currentSignals.get(direction);
        if (color == null) color = SignalColor.RED;

        double housingWidth = 20.0 * scale;
        double housingHeight = 50.0 * scale;
        double lampRadius = 4.5 * scale;
        double lampCenter = x + housingWidth / 2.0;

        // Outer housing
        gc.setFill(Color.web("#121316"));
        gc.fillRoundRect(x, y, housingWidth, housingHeight, 6 * scale, 6 * scale);
        gc.setStroke(Color.web("#353a45"));
        gc.setLineWidth(1.5 * scale);
        gc.strokeRoundRect(x, y, housingWidth, housingHeight, 6 * scale, 6 * scale);

        // Lamps: Red (top), Yellow (mid), Green (bottom)
        double rY = y + 10 * scale;
        double yY = y + 25 * scale;
        double gY = y + 40 * scale;

        // Red lamp
        boolean isRed = (color == SignalColor.RED);
        gc.setFill(isRed ? Color.web("#ff3b30") : Color.web("#300f0f"));
        gc.fillOval(lampCenter - lampRadius, rY - lampRadius, lampRadius * 2, lampRadius * 2);

        // Yellow lamp
        boolean isYellow = (color == SignalColor.YELLOW);
        gc.setFill(isYellow ? Color.web("#ffcc00") : Color.web("#302700"));
        gc.fillOval(lampCenter - lampRadius, yY - lampRadius, lampRadius * 2, lampRadius * 2);

        // Green lamp
        boolean isGreen = (color == SignalColor.GREEN);
        gc.setFill(isGreen ? Color.web("#34c759") : Color.web("#07220e"));
        gc.fillOval(lampCenter - lampRadius, gY - lampRadius, lampRadius * 2, lampRadius * 2);

        // Outline glow on active lamp
        gc.setLineWidth(1.0 * scale);
        if (isRed) {
            gc.setStroke(Color.web("#ff6961"));
            gc.strokeOval(lampCenter - lampRadius, rY - lampRadius, lampRadius * 2, lampRadius * 2);
        } else if (isYellow) {
            gc.setStroke(Color.web("#ffe066"));
            gc.strokeOval(lampCenter - lampRadius, yY - lampRadius, lampRadius * 2, lampRadius * 2);
        } else if (isGreen) {
            gc.setStroke(Color.web("#7ee787"));
            gc.strokeOval(lampCenter - lampRadius, gY - lampRadius, lampRadius * 2, lampRadius * 2);
        }

        drawSignalCountdown(gc, g, x, y, housingWidth, housingHeight, status, direction);
    }

    /**
     * Draws a compact, engine-synchronised countdown card beside a signal head.
     *
     * <p>All four cards use one centralised placement rule: the card sits on the
     * outer side of its signal (left for the left-mounted North/West signals,
     * right for the right-mounted South/East signals) and is vertically centred
     * on the housing. This keeps every card clear of the signal housing, the road
     * markings and the per-approach queue badge, and it is clamped to the canvas
     * so it stays fully visible at every window size.</p>
     *
     * <p>Green and yellow show remaining time; red shows the predicted time until
     * green. All values come directly from the controller via the snapshot.</p>
     */
    private void drawSignalCountdown(GraphicsContext gc, IntersectionGeometry g,
                                     double x, double y,
                                     double housingWidth, double housingHeight,
                                     SignalStatus status, Direction direction) {
        if (status == null) {
            return;
        }
        double scale = g.scale();
        String line1;
        String line2;
        Color color;
        switch (status.color()) {
            case GREEN -> {
                line1 = "GREEN";
                line2 = Math.ceil(status.remainingGreenSeconds()) + "s";
                color = Color.web("#34c759");
            }
            case YELLOW -> {
                line1 = "YELLOW";
                line2 = Math.ceil(status.remainingYellowSeconds()) + "s";
                color = Color.web("#ffcc00");
            }
            default -> {
                line1 = "RED";
                line2 = "G " + Math.ceil(status.expectedGreenInSeconds()) + "s";
                color = Color.web("#ff6961");
            }
        }

        double fontSize = Math.max(8.0, 9.0 * scale);
        boolean placeLeft = (direction == Direction.NORTH || direction == Direction.WEST);
        CountdownLayout.Box box = CountdownLayout.compute(
                x, y, housingWidth, housingHeight, placeLeft, scale, g.width(), g.height());
        double boxX = box.x();
        double boxY = box.y();
        double boxWidth = box.width();
        double boxHeight = box.height();
        double centerX = boxX + boxWidth / 2.0;

        gc.setFill(Color.web("#101319", 0.94));
        gc.fillRoundRect(boxX, boxY, boxWidth, boxHeight, 6 * scale, 6 * scale);
        gc.setStroke(Color.web("#3a4150"));
        gc.setLineWidth(1.0 * scale);
        gc.strokeRoundRect(boxX, boxY, boxWidth, boxHeight, 6 * scale, 6 * scale);

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, fontSize));
        gc.setFill(color);
        gc.fillText(line1, centerX, boxY + boxHeight * 0.42);
        gc.setFill(Color.web("#d7dbe3"));
        gc.fillText(line2, centerX, boxY + boxHeight * 0.82);
    }
}
