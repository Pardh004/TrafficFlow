package com.trafficflow.ui;

/**
 * Central dark-theme palette and reusable style strings for the TrafficFlow
 * control-centre interface. Keeping styles here prevents visual drift between
 * panels.
 */
final class UiTheme {

    static final String BG = "#0d0f13";
    static final String PANEL = "#15181e";
    static final String PANEL_ALT = "#1b1f27";
    static final String PANEL_RAISED = "#20242d";
    static final String BORDER = "#2a2f3a";
    static final String BORDER_SOFT = "#232833";
    static final String TEXT = "#e7eaf0";
    static final String MUTED = "#8b92a0";
    static final String ACCENT = "#61afef";
    static final String GREEN = "#34c759";
    static final String YELLOW = "#ffcc00";
    static final String RED = "#ff453a";
    static final String PURPLE = "#c678dd";
    static final String ORANGE = "#e5a05b";

    private UiTheme() {
    }

    static String card() {
        return "-fx-background-color: " + PANEL + "; "
                + "-fx-background-radius: 10; "
                + "-fx-border-color: " + BORDER + "; "
                + "-fx-border-radius: 10; "
                + "-fx-border-width: 1;";
    }

    static String raisedCard() {
        return "-fx-background-color: " + PANEL_ALT + "; "
                + "-fx-background-radius: 8; "
                + "-fx-border-color: " + BORDER_SOFT + "; "
                + "-fx-border-radius: 8; "
                + "-fx-border-width: 1;";
    }

    static String title(String size, String color) {
        return "-fx-font-family: 'Segoe UI', sans-serif; "
                + "-fx-font-size: " + size + "; "
                + "-fx-font-weight: bold; "
                + "-fx-text-fill: " + color + ";";
    }

    static String text(String size, String color) {
        return "-fx-font-family: 'Segoe UI', sans-serif; "
                + "-fx-font-size: " + size + "; "
                + "-fx-text-fill: " + color + ";";
    }

    static String pill(String color) {
        return "-fx-background-color: " + PANEL_RAISED + "; "
                + "-fx-background-radius: 14; "
                + "-fx-border-color: " + color + "; "
                + "-fx-border-radius: 14; "
                + "-fx-border-width: 1; "
                + "-fx-padding: 5 12 5 12; "
                + "-fx-text-fill: " + color + "; "
                + "-fx-font-family: 'Segoe UI', sans-serif; "
                + "-fx-font-size: 11px; "
                + "-fx-font-weight: bold;";
    }

    static String buttonBase() {
        return "-fx-background-color: " + PANEL_RAISED + "; "
                + "-fx-text-fill: " + TEXT + "; "
                + "-fx-background-radius: 7; "
                + "-fx-border-color: " + BORDER + "; "
                + "-fx-border-radius: 7; "
                + "-fx-border-width: 1; "
                + "-fx-font-family: 'Segoe UI', sans-serif; "
                + "-fx-font-size: 12px; "
                + "-fx-font-weight: bold; "
                + "-fx-padding: 7 16 7 16; "
                + "-fx-cursor: hand;";
    }

    static String accentButton(String color) {
        return "-fx-background-color: " + color + "; "
                + "-fx-text-fill: #10131a; "
                + "-fx-background-radius: 7; "
                + "-fx-font-family: 'Segoe UI', sans-serif; "
                + "-fx-font-size: 12px; "
                + "-fx-font-weight: bold; "
                + "-fx-padding: 7 16 7 16; "
                + "-fx-cursor: hand;";
    }

    static String combo() {
        return "-fx-background-color: " + PANEL_RAISED + "; "
                + "-fx-text-fill: " + TEXT + "; "
                + "-fx-background-radius: 7; "
                + "-fx-border-color: " + BORDER + "; "
                + "-fx-border-radius: 7; "
                + "-fx-border-width: 1;";
    }
}
