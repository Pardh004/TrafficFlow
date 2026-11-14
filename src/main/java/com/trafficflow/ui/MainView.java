package com.trafficflow.ui;

import com.trafficflow.app.TrafficSystemController;
import com.trafficflow.model.EmergencyStatus;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficPhase;
import com.trafficflow.model.TrafficSnapshot;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Professional traffic-management layout:
 *  - Header with branding, operating mode, run status, active phase and emergency state.
 *  - Central intersection visualisation.
 *  - Tabbed analytics and operator panels on the right.
 *  - Bottom control bar.
 *
 * The view only renders immutable snapshots and forwards user intent to the
 * application controller through the child panels.
 */
public class MainView extends BorderPane {

    private final TrafficSystemController controller;
    private final IntersectionView intersectionView;
    private final AnalyticsPanel analyticsPanel;
    private final OperatorPanel operatorPanel;
    private final ComparisonPanel comparisonPanel;
    private final ControlPanel controlPanel;

    private final Label modePill = new Label("ADAPTIVE");
    private final Label statusPill = new Label("READY");
    private final Label phasePill = new Label("ALL RED");
    private final Label emergencyPill = new Label("EMERGENCY PRIORITY");
    private final Circle phaseDot = new Circle(5.0, Color.web(UiTheme.GREEN));

    public MainView(TrafficSystemController controller) {
        this.controller = controller;
        setStyle("-fx-background-color: " + UiTheme.BG + ";");

        this.intersectionView = new IntersectionView();
        this.analyticsPanel = new AnalyticsPanel();
        this.operatorPanel = new OperatorPanel(controller);
        this.comparisonPanel = new ComparisonPanel(controller);
        this.controlPanel = new ControlPanel(controller);

        setTop(buildHeader());
        setCenter(buildCenter());
        setBottom(controlPanel);

        update(controller.createSnapshot());
    }

    private HBox buildHeader() {
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 20, 12, 20));
        header.setStyle("-fx-background-color: " + UiTheme.PANEL + "; "
                + "-fx-border-color: transparent transparent " + UiTheme.BORDER + " transparent; "
                + "-fx-border-width: 1;");

        VBox brand = new VBox(2);
        Label title = new Label("TrafficFlow");
        title.setStyle(UiTheme.title("21px", UiTheme.TEXT));
        Label subtitle = new Label("Intelligent Traffic Management System");
        subtitle.setStyle(UiTheme.text("11px", UiTheme.MUTED));
        brand.getChildren().addAll(title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        modePill.setStyle(UiTheme.pill(UiTheme.ACCENT));
        statusPill.setStyle(UiTheme.pill(UiTheme.GREEN));

        HBox phasePillBox = new HBox(7, phaseDot, phasePill);
        phasePillBox.setAlignment(Pos.CENTER);
        phasePillBox.setStyle("-fx-background-color: " + UiTheme.PANEL_RAISED + "; "
                + "-fx-background-radius: 14; "
                + "-fx-border-color: " + UiTheme.BORDER + "; "
                + "-fx-border-radius: 14; "
                + "-fx-border-width: 1; "
                + "-fx-padding: 5 12 5 10;");
        phasePill.setStyle(UiTheme.title("11px", UiTheme.TEXT));

        emergencyPill.setStyle(UiTheme.pill(UiTheme.RED));
        emergencyPill.setVisible(false);
        emergencyPill.setManaged(false);

        header.getChildren().addAll(brand, spacer, modePill, statusPill, phasePillBox, emergencyPill);
        return header;
    }

    private SplitPane buildCenter() {
        StackPane intersectionContainer = new StackPane(intersectionView);
        intersectionContainer.setStyle("-fx-background-color: " + UiTheme.BG + ";");
        SplitPane.setResizableWithParent(intersectionContainer, true);

        Tab analyticsTab = new Tab("Analytics", analyticsPanel);
        analyticsTab.setClosable(false);
        Tab operatorTab = new Tab("Operator", operatorPanel);
        operatorTab.setClosable(false);
        Tab comparisonTab = new Tab("Comparison", comparisonPanel);
        comparisonTab.setClosable(false);

        TabPane sideTabs = new TabPane(analyticsTab, operatorTab, comparisonTab);
        sideTabs.setPrefWidth(460);
        sideTabs.setMinWidth(400);
        sideTabs.setStyle("-fx-background-color: " + UiTheme.BG + "; "
                + "-fx-tab-min-height: 30; "
                + "-fx-tab-max-height: 30;");

        SplitPane split = new SplitPane(intersectionContainer, sideTabs);
        split.setOrientation(Orientation.HORIZONTAL);
        split.setDividerPositions(0.68);
        split.setStyle("-fx-background-color: " + UiTheme.BG + ";");
        return split;
    }

    /**
     * Updates every component from an immutable traffic snapshot.
     */
    public void update(TrafficSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        intersectionView.updateSnapshot(snapshot);
        analyticsPanel.update(snapshot);
        operatorPanel.update(snapshot);
        comparisonPanel.update(snapshot);
        controlPanel.update(snapshot);

        modePill.setText(snapshot.operatingMode().toUpperCase());
        modePill.setStyle(UiTheme.pill(modeColor(snapshot.operatingMode())));

        statusPill.setText(currentStatusText());
        statusPill.setStyle(UiTheme.pill(currentStatusColor()));

        TrafficPhase phase = snapshot.simulation().currentPhase();
        phasePill.setText(phase.name().replace('_', ' '));
        phaseDot.setFill(colorForPhase(phase));

        EmergencyStatus emergency = snapshot.emergencyStatus();
        if (emergency.active()) {
            emergencyPill.setText(emergency.label());
            emergencyPill.setVisible(true);
            emergencyPill.setManaged(true);
        } else {
            emergencyPill.setVisible(false);
            emergencyPill.setManaged(false);
        }
    }

    private String currentStatusText() {
        if (controller.isCompleted()) {
            return "COMPLETED";
        }
        if (controller.isRunning()) {
            return "RUNNING";
        }
        if (controller.isPaused()) {
            return "PAUSED";
        }
        return "READY";
    }

    private String currentStatusColor() {
        if (controller.isCompleted()) {
            return UiTheme.PURPLE;
        }
        if (controller.isRunning()) {
            return UiTheme.GREEN;
        }
        if (controller.isPaused()) {
            return UiTheme.YELLOW;
        }
        return UiTheme.ACCENT;
    }

    private static String modeColor(String mode) {
        return switch (mode) {
            case "MANUAL" -> UiTheme.YELLOW;
            case "FIXED_TIME" -> UiTheme.PURPLE;
            default -> UiTheme.ACCENT;
        };
    }

    private static Color colorForPhase(TrafficPhase phase) {
        if (phase.isGreen()) {
            return Color.web(UiTheme.GREEN);
        }
        if (phase.isYellow()) {
            return Color.web(UiTheme.YELLOW);
        }
        return Color.web(UiTheme.RED);
    }

    public IntersectionView getIntersectionView() {
        return intersectionView;
    }
}
