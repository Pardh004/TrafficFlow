package com.trafficflow.ui;

import com.trafficflow.analytics.PerformanceComparison;
import com.trafficflow.app.TrafficSystemController;
import com.trafficflow.model.TrafficSnapshot;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Performance comparison panel that runs the Fixed-Time and Adaptive
 * controllers headlessly under identical conditions and displays the measured
 * outcomes. Results are simulation measurements, not real-world traffic data.
 */
public class ComparisonPanel extends VBox {

    private final TrafficSystemController controller;

    private final Label scenarioLabel = new Label();
    private final Label conditionsLabel = new Label();
    private final Label statusLabel = new Label("Run a comparison to measure both controllers.");
    private final GridPane resultsGrid = new GridPane();
    private final Button runButton = new Button("Run Comparison");

    public ComparisonPanel(TrafficSystemController controller) {
        this.controller = controller;
        setSpacing(12);
        setPadding(new Insets(14));
        setStyle("-fx-background-color: " + UiTheme.BG + ";");

        Label title = new Label("Fixed-Time vs Adaptive");
        title.setStyle(UiTheme.title("15px", UiTheme.TEXT));

        Label disclaimer = new Label(
                "Results are simulation outcomes measured under identical scenario, seed and timing — "
                        + "not real-world traffic measurements.");
        disclaimer.setStyle(UiTheme.text("10px", UiTheme.MUTED));
        disclaimer.setWrapText(true);

        scenarioLabel.setStyle(UiTheme.text("11px", UiTheme.ACCENT));
        conditionsLabel.setStyle(UiTheme.text("10px", UiTheme.MUTED));

        runButton.setStyle(UiTheme.accentButton(UiTheme.ACCENT));
        runButton.setOnAction(e -> runComparison());

        statusLabel.setStyle(UiTheme.text("10px", UiTheme.MUTED));
        statusLabel.setWrapText(true);

        configureResultsGrid();

        VBox content = new VBox(12, title, disclaimer, scenarioLabel, conditionsLabel, runButton, statusLabel, resultsGrid);
        content.setPadding(new Insets(2, 2, 12, 2));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: " + UiTheme.BG + "; -fx-background-color: " + UiTheme.BG + ";");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);

        update(null);
    }

    private void configureResultsGrid() {
        resultsGrid.setHgap(0);
        resultsGrid.setVgap(0);
        resultsGrid.setStyle(UiTheme.card());
        resultsGrid.setPadding(new Insets(2));
        ColumnConstraints metric = new ColumnConstraints();
        metric.setPercentWidth(40);
        ColumnConstraints fixedCol = new ColumnConstraints();
        fixedCol.setPercentWidth(30);
        ColumnConstraints adaptiveCol = new ColumnConstraints();
        adaptiveCol.setPercentWidth(30);
        resultsGrid.getColumnConstraints().addAll(metric, fixedCol, adaptiveCol);
    }

    private void runComparison() {
        runButton.setDisable(true);
        statusLabel.setText("Running both controllers under identical conditions…");
        try {
            PerformanceComparison.Report report = controller.runComparison();
            renderReport(report);
            statusLabel.setText("Comparison complete — both runs used the same seed and scenario.");
        } catch (RuntimeException ex) {
            statusLabel.setText("Comparison failed: " + ex.getMessage());
        } finally {
            runButton.setDisable(false);
        }
    }

    private void renderReport(PerformanceComparison.Report report) {
        resultsGrid.getChildren().clear();
        scenarioLabel.setText("Scenario: " + report.scenarioName());
        conditionsLabel.setText(String.format("Seed %d  ·  %.0fs simulation  ·  identical configuration",
                report.seed(), report.configuredDurationSeconds()));

        addHeaderCell("Metric", 0);
        addHeaderCell("Fixed-Time", 1);
        addHeaderCell("Adaptive", 2);

        PerformanceComparison.Result fixed = report.fixedTime();
        PerformanceComparison.Result adaptive = report.adaptive();

        addRow(1, "Average wait", fixed.averageWaitingTime(), adaptive.averageWaitingTime(),
                v -> fmt(v) + "s", true);
        addRow(2, "Maximum wait", fixed.maximumWaitingTime(), adaptive.maximumWaitingTime(),
                v -> fmt(v) + "s", true);
        addRow(3, "Average queue", fixed.averageQueueLength(), adaptive.averageQueueLength(),
                v -> fmt(v), true);
        addRow(4, "Vehicles processed", fixed.vehiclesProcessed(), adaptive.vehiclesProcessed(),
                v -> String.valueOf((int) v), false);
        addRow(5, "Throughput", fixed.throughputPerMinute(), adaptive.throughputPerMinute(),
                v -> fmt(v) + " /min", false);
        addRow(6, "Simulation duration", fixed.simulationDurationSeconds(), adaptive.simulationDurationSeconds(),
                v -> fmt(v) + "s", false);
    }

    private void addHeaderCell(String text, int column) {
        Label label = new Label(text);
        label.setStyle(UiTheme.title("11px", UiTheme.MUTED));
        label.setPadding(new Insets(8, 10, 8, 10));
        resultsGrid.add(label, column, 0);
    }

    private void addRow(int row, String title, double fixedValue, double adaptiveValue,
                        java.util.function.DoubleFunction<String> formatter, boolean lowerIsBetter) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle(UiTheme.text("11px", UiTheme.MUTED));
        titleLabel.setPadding(new Insets(7, 10, 7, 10));
        resultsGrid.add(titleLabel, 0, row);

        boolean adaptiveBetter = lowerIsBetter ? adaptiveValue < fixedValue : adaptiveValue > fixedValue;
        boolean fixedBetter = lowerIsBetter ? fixedValue < adaptiveValue : fixedValue > adaptiveValue;

        Label fixedLabel = new Label(formatter.apply(fixedValue));
        fixedLabel.setStyle(UiTheme.title("12px", fixedBetter ? UiTheme.GREEN : UiTheme.TEXT));
        fixedLabel.setPadding(new Insets(7, 10, 7, 10));
        resultsGrid.add(fixedLabel, 1, row);

        Label adaptiveLabel = new Label(formatter.apply(adaptiveValue));
        adaptiveLabel.setStyle(UiTheme.title("12px", adaptiveBetter ? UiTheme.GREEN : UiTheme.TEXT));
        adaptiveLabel.setPadding(new Insets(7, 10, 7, 10));
        resultsGrid.add(adaptiveLabel, 2, row);
    }

    private static String fmt(double value) {
        return String.format("%.1f", value);
    }

    /**
     * Refreshes the scenario label from the current snapshot/controller state.
     */
    public void update(TrafficSnapshot snapshot) {
        scenarioLabel.setText("Scenario: " + controller.getScenario().displayName());
        conditionsLabel.setText(String.format("Seed fixed  ·  %.0fs simulation",
                controller.getDuration()));
    }
}
