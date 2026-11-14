package com.trafficflow.ui;

import com.trafficflow.app.TrafficSystemController;
import com.trafficflow.app.TrafficSystemController.ControllerAlgorithm;
import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.TrafficScenario;
import com.trafficflow.model.Direction;
import com.trafficflow.model.TrafficSnapshot;
import com.trafficflow.service.OperatingMode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Bottom control bar: lifecycle controls, simulation speed, scenario selection,
 * controller selection and operating-mode selection. All actions delegate to the
 * application controller; no simulation logic lives here.
 */
public class ControlPanel extends VBox {

    private final TrafficSystemController controller;

    private final Label clockLabel = new Label("t = 0.0s");
    private final Label stateLabel = new Label("READY");

    private final ComboBox<ScenarioPreset> scenarioBox = new ComboBox<>();
    private final ComboBox<ControllerAlgorithm> controllerBox = new ComboBox<>();
    private final ComboBox<OperatingMode> modeBox = new ComboBox<>();

    private boolean suppressEvents = false;
    private ScenarioPreset previousScenario = ScenarioPreset.NORMAL_TRAFFIC;

    public ControlPanel(TrafficSystemController controller) {
        this.controller = controller;
        setSpacing(8);
        setPadding(new Insets(10, 16, 10, 16));
        setStyle("-fx-background-color: " + UiTheme.PANEL + "; "
                + "-fx-border-color: " + UiTheme.BORDER + " transparent transparent transparent; "
                + "-fx-border-width: 1;");

        getChildren().add(buildLifecycleRow());
        getChildren().add(buildSelectionRow());
    }

    private HBox buildLifecycleRow() {
        Button start = styledButton("Start", UiTheme.GREEN);
        Button pause = styledButton("Pause", UiTheme.YELLOW);
        Button resume = styledButton("Resume", UiTheme.ACCENT);
        Button reset = styledButton("Reset", UiTheme.RED);

        start.setOnAction(e -> controller.start());
        pause.setOnAction(e -> controller.pause());
        resume.setOnAction(e -> controller.resume());
        reset.setOnAction(e -> controller.reset());

        HBox speedBox = buildSpeedSelector();

        stateLabel.setStyle(UiTheme.pill(UiTheme.GREEN));
        clockLabel.setStyle(UiTheme.text("12px", UiTheme.MUTED));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(8, start, pause, resume, reset, separator(), speedBox, spacer, clockLabel, stateLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox buildSpeedSelector() {
        Label label = new Label("Speed");
        label.setStyle(UiTheme.text("11px", UiTheme.MUTED));

        ToggleGroup group = new ToggleGroup();
        HBox box = new HBox(4);
        box.setAlignment(Pos.CENTER_LEFT);
        for (String speed : new String[]{"0.5x", "1x", "2x", "4x"}) {
            ToggleButton button = new ToggleButton(speed);
            button.setToggleGroup(group);
            button.setStyle(UiTheme.buttonBase());
            button.setOnAction(e -> {
                button.setSelected(true);
                controller.setSpeedMultiplier(parseSpeed(speed));
            });
            if ("1x".equals(speed)) {
                button.setSelected(true);
            }
            box.getChildren().add(button);
        }
        HBox wrap = new HBox(6, label, box);
        wrap.setAlignment(Pos.CENTER_LEFT);
        return wrap;
    }

    private double parseSpeed(String text) {
        return Double.parseDouble(text.replace("x", ""));
    }

    private HBox buildSelectionRow() {
        configureScenarioBox();
        configureControllerBox();
        configureModeBox();

        HBox scenarioGroup = labelled("Scenario", scenarioBox);
        HBox controllerGroup = labelled("Controller", controllerBox);
        HBox modeGroup = labelled("Mode", modeBox);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(18, scenarioGroup, controllerGroup, modeGroup, spacer);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private HBox labelled(String title, ComboBox<?> box) {
        Label label = new Label(title);
        label.setStyle(UiTheme.text("11px", UiTheme.MUTED));
        box.setStyle(UiTheme.combo());
        HBox boxWrap = new HBox(6, label, box);
        boxWrap.setAlignment(Pos.CENTER_LEFT);
        return boxWrap;
    }

    private void configureScenarioBox() {
        scenarioBox.getItems().setAll(ScenarioPreset.values());
        scenarioBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScenarioPreset preset) {
                return preset == null ? "" : preset.getDisplayName();
            }

            @Override
            public ScenarioPreset fromString(String string) {
                return null;
            }
        });
        scenarioBox.setValue(ScenarioPreset.NORMAL_TRAFFIC);
        scenarioBox.setOnAction(e -> {
            if (suppressEvents) {
                return;
            }
            ScenarioPreset selected = scenarioBox.getValue();
            if (selected == null) {
                return;
            }
            if (selected == ScenarioPreset.CUSTOM) {
                TrafficScenario custom = promptCustomScenario();
                if (custom == null) {
                    suppressEvents = true;
                    scenarioBox.setValue(previousScenario);
                    suppressEvents = false;
                } else {
                    controller.setScenario(custom);
                }
                return;
            }
            previousScenario = selected;
            controller.setScenario(TrafficScenario.fromPreset(selected));
        });
    }

    /**
     * Prompts for per-approach arrival rates and builds a custom scenario.
     */
    private TrafficScenario promptCustomScenario() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Custom Traffic Scenario");
        dialog.setHeaderText("Set arrival rate (vehicles per minute) for each approach");

        ButtonType apply = new ButtonType("Apply", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(apply, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));

        Map<Direction, Spinner<Integer>> spinners = new EnumMap<>(Direction.class);
        int row = 0;
        for (Direction direction : Direction.values()) {
            Label label = new Label(direction.name());
            label.setStyle(UiTheme.text("12px", UiTheme.TEXT));
            Spinner<Integer> spinner = new Spinner<>(0, 60, 12);
            spinner.setEditable(true);
            spinners.put(direction, spinner);
            grid.add(label, 0, row);
            grid.add(spinner, 1, row);
            row++;
        }
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != apply) {
            return null;
        }

        Map<Direction, Double> rates = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            rates.put(direction, spinners.get(direction).getValue().doubleValue());
        }
        return TrafficScenario.custom("Custom Traffic", rates);
    }

    private void configureControllerBox() {
        controllerBox.getItems().setAll(ControllerAlgorithm.values());
        controllerBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ControllerAlgorithm algorithm) {
                return algorithm == null ? "" : algorithm.getDisplayName();
            }

            @Override
            public ControllerAlgorithm fromString(String string) {
                return null;
            }
        });
        controllerBox.setValue(controller.getControllerAlgorithm());
        controllerBox.setOnAction(e -> {
            if (suppressEvents) {
                return;
            }
            ControllerAlgorithm selected = controllerBox.getValue();
            if (selected != null && selected != controller.getControllerAlgorithm()) {
                if (confirm("Change controller",
                        "Switching the signal algorithm resets the current simulation. Continue?")) {
                    controller.setControllerAlgorithm(selected);
                } else {
                    syncSelection();
                }
            }
        });
    }

    private void configureModeBox() {
        modeBox.getItems().setAll(OperatingMode.values());
        modeBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(OperatingMode mode) {
                return mode == null ? "" : mode.getDisplayName();
            }

            @Override
            public OperatingMode fromString(String string) {
                return null;
            }
        });
        modeBox.setValue(controller.getOperatingMode());
        modeBox.setOnAction(e -> {
            if (suppressEvents) {
                return;
            }
            OperatingMode selected = modeBox.getValue();
            if (selected != null && selected != controller.getOperatingMode()) {
                boolean resets = selected == OperatingMode.FIXED_TIME
                        && controller.getControllerAlgorithm() != ControllerAlgorithm.FIXED_TIME;
                if ((resets || selected == OperatingMode.MANUAL)
                        && !confirm("Change operating mode",
                        resets
                                ? "Switching to Fixed-Time rebuilds the simulation. Continue?"
                                : "Enable Manual control mode? Automatic signal decisions will pause.")) {
                    syncSelection();
                    return;
                }
                controller.setOperatingMode(selected);
            }
        });
    }

    /**
     * Refreshes clock/state and keeps selectors aligned with the controller.
     */
    public void update(TrafficSnapshot snapshot) {
        clockLabel.setText(String.format("t = %.1fs", controller.getSimulationTime()));

        String state;
        String color;
        if (controller.isCompleted()) {
            state = "COMPLETED";
            color = UiTheme.PURPLE;
        } else if (controller.isRunning()) {
            state = "RUNNING";
            color = UiTheme.GREEN;
        } else if (controller.isPaused()) {
            state = "PAUSED";
            color = UiTheme.YELLOW;
        } else {
            state = "READY";
            color = UiTheme.ACCENT;
        }
        stateLabel.setText(state);
        stateLabel.setStyle(UiTheme.pill(color));

        syncSelection();
    }

    private void syncSelection() {
        suppressEvents = true;
        controllerBox.setValue(controller.getControllerAlgorithm());
        modeBox.setValue(controller.getOperatingMode());
        suppressEvents = false;
    }

    private static Button styledButton(String text, String accent) {
        Button button = new Button(text);
        button.setStyle(UiTheme.accentButton(accent));
        return button;
    }

    private static Region separator() {
        Region region = new Region();
        region.setPrefWidth(1);
        region.setMinWidth(1);
        region.setStyle("-fx-background-color: " + UiTheme.BORDER + ";");
        region.setPrefHeight(22);
        return region;
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(title);
        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }
}
