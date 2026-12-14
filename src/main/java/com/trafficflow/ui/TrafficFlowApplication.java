package com.trafficflow.ui;

import com.trafficflow.app.TrafficSystemController;
import com.trafficflow.config.ScenarioPreset;
import com.trafficflow.config.SimulationConfig;
import com.trafficflow.config.TrafficScenario;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Main JavaFX application entry point for TrafficFlow.
 *
 * <p>Builds the application controller (which owns the engine, signal management
 * service and scenario manager), the control-centre layout, and drives the
 * simulation from JavaFX's frame loop. The engine keeps its own fixed-step
 * accumulator, so rendering frame-rate never affects determinism.</p>
 */
public class TrafficFlowApplication extends Application {

    private static final double DEFAULT_WIDTH = 1440;
    private static final double DEFAULT_HEIGHT = 900;
    private static final double MIN_WIDTH = 1180;
    private static final double MIN_HEIGHT = 760;

    @Override
    public void start(Stage primaryStage) {
        ScenarioPreset preset = ScenarioPreset.NORMAL_TRAFFIC;
        SimulationConfig config = preset.toConfig();
        TrafficScenario scenario = TrafficScenario.fromPreset(preset);

        TrafficSystemController controller = new TrafficSystemController(config, scenario);
        MainView mainView = new MainView(controller);
        mainView.update(controller.createSnapshot());

        AnimationTimer animationTimer = new AnimationTimer() {
            private long previousFrameNanos = -1L;

            @Override
            public void handle(long now) {
                if (previousFrameNanos < 0L) {
                    previousFrameNanos = now;
                    mainView.update(controller.createSnapshot());
                    return;
                }

                double elapsedSeconds = (now - previousFrameNanos) / 1_000_000_000.0;
                previousFrameNanos = now;

                // Avoid a large catch-up jump after a stalled or resized window.
                elapsedSeconds = Math.min(elapsedSeconds, 0.10);
                controller.update(elapsedSeconds);
                mainView.update(controller.createSnapshot());
            }
        };

        Scene scene = new Scene(mainView, DEFAULT_WIDTH, DEFAULT_HEIGHT);
        primaryStage.setTitle("TrafficFlow – Intelligent Traffic Management System");
        primaryStage.setMinWidth(MIN_WIDTH);
        primaryStage.setMinHeight(MIN_HEIGHT);
        primaryStage.setScene(scene);

        primaryStage.show();
        animationTimer.start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
