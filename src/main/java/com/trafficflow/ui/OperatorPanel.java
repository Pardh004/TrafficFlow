package com.trafficflow.ui;

import com.trafficflow.app.TrafficSystemController;
import com.trafficflow.model.Direction;
import com.trafficflow.model.EmergencyStatus;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.service.ManualRequest;
import com.trafficflow.service.OperatingMode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Operator panel for manual signal control and emergency priority. All requests
 * are submitted through the {@link TrafficSystemController}; the panel never
 * changes signal colours directly.
 */
public class OperatorPanel extends VBox {

    private final TrafficSystemController controller;

    private final Label modeLabel = new Label("ADAPTIVE");
    private final ToggleButton manualToggle = new ToggleButton("Manual Mode");
    private final Label manualFeedback = new Label("");

    private final ComboBox<Direction> manualDirection = new ComboBox<>();
    private final Slider durationSlider;
    private final Label durationLabel = new Label();
    private final Button requestButton = new Button("Request Green");

    private final ComboBox<Direction> emergencyDirection = new ComboBox<>();
    private final Button emergencyButton = new Button("Activate Emergency Priority");
    private final Button cancelEmergencyButton = new Button("Cancel Emergency");
    private final Label emergencyStatusLabel = new Label("No emergency priority");

    private final ListView<String> historyList = new ListView<>();

    private int lastHistorySize = -1;
    private boolean suppressEvents = false;

    public OperatorPanel(TrafficSystemController controller) {
        this.controller = controller;
        double minGreen = controller.getTimingConfig().getMinGreenDuration();
        double maxGreen = controller.getTimingConfig().getMaxGreenDuration();
        this.durationSlider = new Slider(minGreen, maxGreen, Math.min(20.0, maxGreen));

        setSpacing(12);
        setPadding(new Insets(14));
        setStyle("-fx-background-color: " + UiTheme.BG + ";");

        getChildren().addAll(
                title(),
                modeSection(),
                card("Manual Green Request", manualSection()),
                card("Emergency Priority", emergencySection()),
                card("Manual Intervention History", historySection()));
    }

    private Label title() {
        Label label = new Label("Operator Control");
        label.setStyle(UiTheme.title("15px", UiTheme.TEXT));
        return label;
    }

    private VBox modeSection() {
        modeLabel.setStyle(UiTheme.pill(UiTheme.ACCENT));
        manualToggle.setStyle(UiTheme.buttonBase());
        manualToggle.setOnAction(e -> {
            if (suppressEvents) {
                return;
            }
            if (manualToggle.isSelected()) {
                if (confirm("Enable Manual Mode",
                        "Manual mode pauses automatic signal decisions. Continue?")) {
                    controller.setOperatingMode(OperatingMode.MANUAL);
                    feedback("Manual mode enabled. Request a green for a direction.", UiTheme.ACCENT);
                } else {
                    manualToggle.setSelected(false);
                }
            } else {
                controller.setOperatingMode(OperatingMode.ADAPTIVE);
                feedback("Returned to adaptive operation.", UiTheme.GREEN);
            }
        });

        Button adaptive = new Button("Return to Adaptive");
        adaptive.setStyle(UiTheme.accentButton(UiTheme.GREEN));
        adaptive.setOnAction(e -> {
            controller.setOperatingMode(OperatingMode.ADAPTIVE);
            feedback("Returned to adaptive operation.", UiTheme.GREEN);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(8, manualToggle, adaptive, spacer, modeLabel);
        row.setAlignment(Pos.CENTER_LEFT);

        manualFeedback.setStyle(UiTheme.text("10px", UiTheme.MUTED));
        manualFeedback.setWrapText(true);

        VBox box = new VBox(8, row, manualFeedback);
        return box;
    }

    private VBox manualSection() {
        configureDirectionBox(manualDirection);
        manualDirection.setValue(Direction.NORTH);

        durationSlider.setShowTickMarks(true);
        durationSlider.setMajorTickUnit(5);
        durationSlider.setMinorTickCount(4);
        durationSlider.setBlockIncrement(1);
        durationSlider.setSnapToTicks(false);
        durationSlider.valueProperty().addListener((obs, oldV, newV) ->
                durationLabel.setText("Requested green: " + Math.round(newV.doubleValue()) + "s"));
        durationLabel.setText("Requested green: " + Math.round(durationSlider.getValue()) + "s");
        durationLabel.setStyle(UiTheme.text("11px", UiTheme.MUTED));

        requestButton.setStyle(UiTheme.accentButton(UiTheme.ACCENT));
        requestButton.setOnAction(e -> {
            Direction direction = manualDirection.getValue();
            double seconds = durationSlider.getValue();
            if (direction == null) {
                return;
            }
            if (controller.getOperatingMode() != OperatingMode.MANUAL) {
                feedback("Enable Manual mode before requesting a green.", UiTheme.YELLOW);
                return;
            }
            boolean accepted = controller.requestManualGreen(direction, seconds);
            if (accepted) {
                feedback("Queued request: " + direction + " for " + Math.round(seconds) + "s.", UiTheme.GREEN);
            } else {
                feedback("Request rejected by the controller.", UiTheme.RED);
            }
        });

        HBox directionRow = labelled("Direction", manualDirection);
        VBox box = new VBox(8, directionRow, durationLabel, durationSlider, requestButton);
        return box;
    }

    private VBox emergencySection() {
        configureDirectionBox(emergencyDirection);
        emergencyDirection.setValue(Direction.WEST);

        emergencyButton.setStyle(UiTheme.accentButton(UiTheme.RED));
        emergencyButton.setOnAction(e -> {
            Direction direction = emergencyDirection.getValue();
            if (direction == null) {
                return;
            }
            if (confirm("Activate Emergency Priority",
                    "Grant emergency priority to the " + direction + " approach? Signal safety transitions are preserved.")) {
                boolean activated = controller.activateEmergency(direction);
                feedback(activated
                                ? "Emergency priority activated: " + direction
                                : "Emergency priority could not be activated right now.",
                        activated ? UiTheme.RED : UiTheme.YELLOW);
            }
        });

        cancelEmergencyButton.setStyle(UiTheme.buttonBase());
        cancelEmergencyButton.setOnAction(e -> {
            controller.cancelEmergency();
            feedback("Emergency priority cancelled.", UiTheme.MUTED);
        });

        emergencyStatusLabel.setStyle(UiTheme.pill(UiTheme.MUTED));
        emergencyStatusLabel.setWrapText(true);

        HBox directionRow = labelled("Direction", emergencyDirection);
        HBox buttons = new HBox(8, emergencyButton, cancelEmergencyButton);
        buttons.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8, emergencyStatusLabel, directionRow, buttons);
        return box;
    }

    private VBox historySection() {
        historyList.setPrefHeight(150);
        historyList.setStyle("-fx-background-color: " + UiTheme.PANEL_ALT + "; "
                + "-fx-control-inner-background: " + UiTheme.PANEL_ALT + "; "
                + "-fx-text-fill: " + UiTheme.TEXT + ";");
        VBox box = new VBox(historyList);
        VBox.setVgrow(historyList, Priority.ALWAYS);
        return box;
    }

    private <T> void configureDirectionBox(ComboBox<Direction> box) {
        box.getItems().setAll(Direction.values());
        box.setStyle(UiTheme.combo());
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Direction direction) {
                return direction == null ? "" : direction.name();
            }

            @Override
            public Direction fromString(String string) {
                return null;
            }
        });
    }

    private HBox labelled(String title, ComboBox<?> box) {
        Label label = new Label(title);
        label.setStyle(UiTheme.text("11px", UiTheme.MUTED));
        HBox wrap = new HBox(8, label, box);
        wrap.setAlignment(Pos.CENTER_LEFT);
        return wrap;
    }

    private VBox card(String title, VBox content) {
        VBox box = new VBox(10);
        box.setPadding(new Insets(12));
        box.setStyle(UiTheme.card());
        Label heading = new Label(title);
        heading.setStyle(UiTheme.title("12px", UiTheme.TEXT));
        box.getChildren().addAll(heading, content);
        return box;
    }

    private void feedback(String message, String color) {
        manualFeedback.setText(message);
        manualFeedback.setStyle(UiTheme.text("10px", color));
    }

    /**
     * Refreshes the operator panel from a snapshot and the controller state.
     */
    public void update(TrafficSnapshot snapshot) {
        boolean manual = controller.getOperatingMode() == OperatingMode.MANUAL;
        modeLabel.setText(controller.getOperatingMode().getDisplayName().toUpperCase());
        modeLabel.setStyle(UiTheme.pill(manual ? UiTheme.YELLOW : UiTheme.ACCENT));

        suppressEvents = true;
        manualToggle.setSelected(manual);
        suppressEvents = false;

        requestButton.setDisable(!manual);
        manualDirection.setDisable(!manual);
        durationSlider.setDisable(!manual);

        EmergencyStatus emergency = controller.getEmergencyStatus();
        if (emergency.active()) {
            emergencyStatusLabel.setText(emergency.label());
            emergencyStatusLabel.setStyle(UiTheme.pill(UiTheme.RED));
        } else {
            emergencyStatusLabel.setText("No emergency priority");
            emergencyStatusLabel.setStyle(UiTheme.pill(UiTheme.MUTED));
        }
        cancelEmergencyButton.setDisable(!emergency.active());

        refreshHistory();
    }

    private void refreshHistory() {
        List<ManualRequest> history = controller.getManualHistory();
        if (history.size() == lastHistorySize) {
            return;
        }
        lastHistorySize = history.size();
        historyList.getItems().clear();
        int start = Math.max(0, history.size() - 40);
        for (int i = start; i < history.size(); i++) {
            ManualRequest request = history.get(i);
            historyList.getItems().add(String.format("#%d %-5s %-9s %s (%.1fs)",
                    request.id(),
                    request.direction(),
                    request.status(),
                    request.detail(),
                    request.resolvedAtSimTime()));
        }
        if (!historyList.getItems().isEmpty()) {
            historyList.scrollTo(historyList.getItems().size() - 1);
        }
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(title);
        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}
