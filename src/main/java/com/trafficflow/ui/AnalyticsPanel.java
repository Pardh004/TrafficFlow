package com.trafficflow.ui;

import com.trafficflow.analytics.AnalyticsSnapshot;
import com.trafficflow.analytics.DirectionMetrics;
import com.trafficflow.analytics.GlobalMetrics;
import com.trafficflow.analytics.ThroughputSample;
import com.trafficflow.model.Direction;
import com.trafficflow.model.SignalColor;
import com.trafficflow.model.TrafficSnapshot;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Live analytics dashboard. All values come from the immutable
 * {@link AnalyticsSnapshot}; nothing is hard-coded. Chart rebuilding is throttled
 * so the JavaFX rendering loop stays inexpensive.
 */
public class AnalyticsPanel extends VBox {

    private final Label generatedValue = valueLabel(UiTheme.TEXT);
    private final Label activeValue = valueLabel(UiTheme.GREEN);
    private final Label processedValue = valueLabel(UiTheme.ACCENT);
    private final Label waitingValue = valueLabel(UiTheme.YELLOW);
    private final Label avgWaitValue = valueLabel(UiTheme.TEXT);
    private final Label maxWaitValue = valueLabel(UiTheme.RED);
    private final Label avgQueueValue = valueLabel(UiTheme.PURPLE);
    private final Label throughputValue = valueLabel(UiTheme.ORANGE);

    private final Map<Direction, DirectionCard> cards = new EnumMap<>(Direction.class);

    private final BarChart<String, Number> queueChart;
    private final LineChart<String, Number> throughputChart;
    private XYChart.Series<String, Number> queueSeries;
    private XYChart.Series<String, Number> approachingSeries;
    private XYChart.Series<String, Number> throughputSeries;

    private double lastChartUpdateTime = Double.NaN;
    private double lastQueueChartTime = Double.NaN;

    public AnalyticsPanel() {
        setSpacing(12);
        setPadding(new Insets(12));
        setStyle("-fx-background-color: " + UiTheme.BG + ";");

        queueChart = buildQueueChart();
        throughputChart = buildThroughputChart();

        VBox content = new VBox(16);
        content.setPadding(new Insets(4, 4, 12, 4));
        content.getChildren().addAll(
                sectionTitle("Global Traffic Metrics"),
                buildGlobalMetrics(),
                sectionTitle("Directional Metrics"),
                buildDirectionCards(),
                sectionTitle("Queue Comparison"),
                queueChart,
                sectionTitle("Throughput Over Time"),
                throughputChart);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: " + UiTheme.BG + "; -fx-background-color: " + UiTheme.BG + ";");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);
    }

    private static Label sectionTitle(String text) {
        Label label = new Label(text);
        label.setStyle(UiTheme.title("13px", UiTheme.TEXT));
        return label;
    }

    private static Label valueLabel(String color) {
        Label label = new Label("0");
        label.setStyle(UiTheme.title("16px", color));
        return label;
    }

    private HBox buildGlobalMetrics() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(25);
            grid.getColumnConstraints().add(cc);
        }
        grid.add(kpi("Generated", generatedValue), 0, 0);
        grid.add(kpi("Active", activeValue), 1, 0);
        grid.add(kpi("Processed", processedValue), 2, 0);
        grid.add(kpi("Waiting", waitingValue), 3, 0);
        grid.add(kpi("Avg Wait", avgWaitValue), 0, 1);
        grid.add(kpi("Max Wait", maxWaitValue), 1, 1);
        grid.add(kpi("Avg Queue", avgQueueValue), 2, 1);
        grid.add(kpi("Veh / min", throughputValue), 3, 1);

        HBox wrap = new HBox(grid);
        HBox.setHgrow(grid, Priority.ALWAYS);
        grid.setMaxWidth(Double.MAX_VALUE);
        return wrap;
    }

    private VBox kpi(String title, Label value) {
        VBox box = new VBox(3);
        box.setPadding(new Insets(10, 12, 10, 12));
        box.setStyle(UiTheme.raisedCard());
        Label titleLabel = new Label(title);
        titleLabel.setStyle(UiTheme.text("10px", UiTheme.MUTED));
        box.getChildren().addAll(titleLabel, value);
        return box;
    }

    private GridPane buildDirectionCards() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(50);
            grid.getColumnConstraints().add(cc);
        }
        int index = 0;
        for (Direction dir : Direction.values()) {
            DirectionCard card = new DirectionCard(dir);
            cards.put(dir, card);
            grid.add(card, index % 2, index / 2);
            index++;
        }
        return grid;
    }

    private BarChart<String, Number> buildQueueChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setForceZeroInRange(true);
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setAnimated(false);
        chart.setLegendVisible(true);
        chart.setPrefHeight(200);
        chart.setStyle("-fx-background-color: transparent;");

        queueSeries = new XYChart.Series<>();
        queueSeries.setName("Queued");
        approachingSeries = new XYChart.Series<>();
        approachingSeries.setName("Approaching");
        chart.getData().add(queueSeries);
        chart.getData().add(approachingSeries);
        return chart;
    }

    private LineChart<String, Number> buildThroughputChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setForceZeroInRange(true);
        LineChart<String, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCreateSymbols(false);
        chart.setPrefHeight(200);
        chart.setStyle("-fx-background-color: transparent;");

        throughputSeries = new XYChart.Series<>();
        throughputSeries.setName("Vehicles / min");
        chart.getData().add(throughputSeries);
        return chart;
    }

    /**
     * Refreshes the dashboard from a traffic snapshot.
     */
    public void update(TrafficSnapshot snapshot) {
        if (snapshot == null || snapshot.analytics() == null) {
            return;
        }
        AnalyticsSnapshot analytics = snapshot.analytics();
        GlobalMetrics global = analytics.global();

        generatedValue.setText(String.valueOf(global.totalVehiclesGenerated()));
        activeValue.setText(String.valueOf(global.activeVehicles()));
        processedValue.setText(String.valueOf(global.totalVehiclesProcessed()));
        waitingValue.setText(String.valueOf(global.totalVehiclesWaiting()));
        avgWaitValue.setText(fmt(global.averageWaitingTime()) + "s");
        maxWaitValue.setText(fmt(global.maximumWaitingTime()) + "s");
        avgQueueValue.setText(fmt(global.averageQueueLength()));
        throughputValue.setText(fmt(global.vehiclesPerMinute()));

        for (Direction dir : Direction.values()) {
            DirectionCard card = cards.get(dir);
            DirectionMetrics metrics = analytics.direction(dir);
            if (card != null && metrics != null) {
                card.update(metrics);
            }
        }

        updateCharts(analytics, snapshot.simulationTime());
    }

    private void updateCharts(AnalyticsSnapshot analytics, double simTime) {
        // Queue chart is cheap but throttled to avoid rebuilding nodes every frame.
        if (Double.isNaN(lastQueueChartTime) || simTime - lastQueueChartTime >= 0.5) {
            lastQueueChartTime = simTime;
            queueSeries.getData().clear();
            approachingSeries.getData().clear();
            for (Direction dir : Direction.values()) {
                DirectionMetrics metrics = analytics.direction(dir);
                if (metrics == null) {
                    continue;
                }
                queueSeries.getData().add(new XYChart.Data<>(dir.name(), metrics.queueLength()));
                approachingSeries.getData().add(new XYChart.Data<>(dir.name(), metrics.approachingVehicles()));
            }
        }

        // Throughput history only changes as samples accumulate; throttle redraws.
        if (!Double.isNaN(lastChartUpdateTime) && simTime - lastChartUpdateTime < 1.0) {
            return;
        }
        lastChartUpdateTime = simTime;

        List<ThroughputSample> history = analytics.throughputHistory();
        int start = Math.max(0, history.size() - 60);
        throughputSeries.getData().clear();
        for (int i = start; i < history.size(); i++) {
            ThroughputSample sample = history.get(i);
            throughputSeries.getData().add(new XYChart.Data<>(
                    fmt(sample.simulationTime()) + "s", sample.vehiclesPerMinute()));
        }
    }

    private static String fmt(double value) {
        return String.format("%.1f", value);
    }

    private static final class DirectionCard extends VBox {
        private final Label queueValue = smallValue();
        private final Label approachingValue = smallValue();
        private final Label avgWaitValue = smallValue();
        private final Label maxWaitValue = smallValue();
        private final Label processedValue = smallValue();
        private final Label signalValue = smallValue();
        private final Label demandValue = smallValue();

        private DirectionCard(Direction direction) {
            setSpacing(5);
            setPadding(new Insets(10, 12, 10, 12));
            setStyle(UiTheme.raisedCard());

            Label header = new Label(direction.name());
            header.setStyle(UiTheme.title("12px", UiTheme.ACCENT));
            getChildren().add(header);

            getChildren().add(row("Queue", queueValue));
            getChildren().add(row("Approaching", approachingValue));
            getChildren().add(row("Avg wait", avgWaitValue));
            getChildren().add(row("Max wait", maxWaitValue));
            getChildren().add(row("Processed", processedValue));
            getChildren().add(row("Signal", signalValue));
            getChildren().add(row("Demand", demandValue));
        }

        private void update(DirectionMetrics metrics) {
            queueValue.setText(String.valueOf(metrics.queueLength()));
            approachingValue.setText(String.valueOf(metrics.approachingVehicles()));
            avgWaitValue.setText(String.format("%.1fs", metrics.averageWaitTime()));
            maxWaitValue.setText(String.format("%.1fs", metrics.maximumWaitTime()));
            processedValue.setText(String.valueOf(metrics.vehiclesProcessed()));

            signalValue.setText(metrics.signalColor().name());
            signalValue.setStyle(smallValueStyle(colorFor(metrics.signalColor())));

            demandValue.setText(metrics.demandLevel().getDisplayName());
            demandValue.setStyle(smallValueStyle(colorFor(metrics.demandLevel())));
        }

        private static HBox row(String title, Label value) {
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            Label titleLabel = new Label(title + ":");
            titleLabel.setStyle(UiTheme.text("10px", UiTheme.MUTED));
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            row.getChildren().addAll(titleLabel, spacer, value);
            return row;
        }

        private static Label smallValue() {
            Label label = new Label("0");
            label.setStyle(smallValueStyle(UiTheme.TEXT));
            return label;
        }

        private static String smallValueStyle(String color) {
            return UiTheme.title("11px", color);
        }

        private static String colorFor(SignalColor color) {
            return switch (color) {
                case GREEN -> UiTheme.GREEN;
                case YELLOW -> UiTheme.YELLOW;
                case RED -> UiTheme.RED;
            };
        }

        private static String colorFor(com.trafficflow.model.DemandLevel level) {
            return switch (level) {
                case LOW -> UiTheme.GREEN;
                case MODERATE -> UiTheme.YELLOW;
                case HIGH -> UiTheme.ORANGE;
                case VERY_HIGH -> UiTheme.RED;
            };
        }
    }
}
