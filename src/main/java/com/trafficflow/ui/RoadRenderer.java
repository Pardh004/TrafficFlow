package com.trafficflow.ui;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;

import java.util.Random;

/**
 * Draws the static intersection environment: terrain, sidewalks, asphalt
 * shading, subtle surface texture, curbs, lane separators and road boundaries.
 *
 * <p>This layer is rendered once per canvas resize; moving vehicles and live
 * signal state are painted on a separate overlay canvas.</p>
 */
final class RoadRenderer {

    private static final Color TERRAIN_CENTER = Color.web("#171a20");
    private static final Color TERRAIN_EDGE = Color.web("#0f1115");

    private static final Color SIDEWALK = Color.web("#1b1e24");
    private static final Color SIDEWALK_TILE = Color.web("#252a33", 0.55);
    private static final Color SIDEWALK_COVER = Color.web("#2b303a");
    private static final Color SIDEWALK_COVER_RIM = Color.web("#3a414d");

    private static final Color CURB = Color.web("#3b414c");
    private static final Color CURB_HIGHLIGHT = Color.web("#4d5563");
    private static final Color CURB_SHADOW = Color.web("#0c0e12");

    private static final Color ASPHALT_DARK = Color.web("#1e2128");
    private static final Color ASPHALT = Color.web("#262a32");
    private static final Color ASPHALT_LIGHT = Color.web("#2b3039");
    private static final Color INTERSECTION_CENTER = Color.web("#30353f");
    private static final Color INTERSECTION_EDGE = Color.web("#272b33");

    private static final Color YELLOW_LINE = Color.web("#e7b62b");
    private static final Color WHITE_LINE = Color.web("#e8ebf0");
    private static final Color CROSSWALK_STRIPE = Color.web("#e9ecf2", 0.78);
    private static final Color LANE_ARROW = Color.web("#c3cad6", 0.58);
    private static final Color LABEL_COLOR = Color.web("#9aa0ac", 0.90);
    private static final Color TACTILE = Color.web("#d9b64a", 0.55);

    private RoadRenderer() {
    }

    static void render(GraphicsContext gc, IntersectionGeometry g) {
        drawTerrain(gc, g);
        drawSidewalks(gc, g);
        drawAsphalt(gc, g);
        drawSurfaceTexture(gc, g);
        drawCurbs(gc, g);
        drawCrosswalkCurbCuts(gc, g);
        drawBoundaryLines(gc, g);
        drawCenterLines(gc, g);
        drawCrosswalks(gc, g);
        drawStopLines(gc, g);
        drawLaneArrows(gc, g);
        drawDirectionLabels(gc, g);
    }

    private static void drawTerrain(GraphicsContext gc, IntersectionGeometry g) {
        gc.setFill(new RadialGradient(
                0.0, 0.0, 0.5, 0.5, 0.72, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, TERRAIN_CENTER),
                new Stop(1.0, TERRAIN_EDGE)));
        gc.fillRect(0, 0, g.width(), g.height());
    }

    private static void drawSidewalks(GraphicsContext gc, IntersectionGeometry g) {
        double leftWidth = g.cx() - g.halfRoad();
        double rightX = g.cx() + g.halfRoad();
        double rightWidth = g.width() - rightX;
        double topHeight = g.cy() - g.halfRoad();
        double bottomY = g.cy() + g.halfRoad();
        double bottomHeight = g.height() - bottomY;

        drawSidewalkQuadrant(gc, 0, 0, leftWidth, topHeight, g.scale());
        drawSidewalkQuadrant(gc, rightX, 0, rightWidth, topHeight, g.scale());
        drawSidewalkQuadrant(gc, 0, bottomY, leftWidth, bottomHeight, g.scale());
        drawSidewalkQuadrant(gc, rightX, bottomY, rightWidth, bottomHeight, g.scale());
    }

    private static void drawSidewalkQuadrant(GraphicsContext gc, double x, double y,
                                             double width, double height, double scale) {
        if (width <= 0 || height <= 0) {
            return;
        }

        gc.setFill(SIDEWALK);
        gc.fillRect(x, y, width, height);

        double tile = Math.max(14.0, 26.0 * scale);
        gc.save();
        gc.beginPath();
        gc.rect(x, y, width, height);
        gc.clip();

        gc.setStroke(SIDEWALK_TILE);
        gc.setLineWidth(Math.max(0.5, 0.7 * scale));
        for (double gx = x + tile; gx < x + width; gx += tile) {
            gc.strokeLine(gx, y, gx, y + height);
        }
        for (double gy = y + tile; gy < y + height; gy += tile) {
            gc.strokeLine(x, gy, x + width, gy);
        }

        // A small utility cover per quadrant adds scale without visual noise.
        double coverX = x + Math.min(width * 0.32, 46.0 * scale);
        double coverY = y + Math.min(height * 0.30, 40.0 * scale);
        double coverRadius = Math.max(3.0, 5.0 * scale);
        gc.setFill(SIDEWALK_COVER);
        gc.fillOval(coverX - coverRadius, coverY - coverRadius,
                coverRadius * 2, coverRadius * 2);
        gc.setStroke(SIDEWALK_COVER_RIM);
        gc.setLineWidth(Math.max(0.6, 0.9 * scale));
        gc.strokeOval(coverX - coverRadius, coverY - coverRadius,
                coverRadius * 2, coverRadius * 2);
        gc.strokeLine(coverX - coverRadius * 0.55, coverY,
                coverX + coverRadius * 0.55, coverY);
        gc.restore();
    }

    private static void drawAsphalt(GraphicsContext gc, IntersectionGeometry g) {
        double left = g.cx() - g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double roadWidth = g.roadWidth();

        LinearGradient vertical = new LinearGradient(
                left, 0, left + roadWidth, 0, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, ASPHALT_DARK),
                new Stop(0.10, ASPHALT),
                new Stop(0.50, ASPHALT_LIGHT),
                new Stop(0.90, ASPHALT),
                new Stop(1.0, ASPHALT_DARK));
        gc.setFill(vertical);
        gc.fillRect(left, 0, roadWidth, g.height());

        LinearGradient horizontal = new LinearGradient(
                0, top, 0, top + roadWidth, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, ASPHALT_DARK),
                new Stop(0.10, ASPHALT),
                new Stop(0.50, ASPHALT_LIGHT),
                new Stop(0.90, ASPHALT),
                new Stop(1.0, ASPHALT_DARK));
        gc.setFill(horizontal);
        gc.fillRect(0, top, g.width(), roadWidth);

        double corner = 18.0 * g.scale();
        gc.setFill(new RadialGradient(
                0.0, 0.0, 0.5, 0.5, 0.75, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, INTERSECTION_CENTER),
                new Stop(1.0, INTERSECTION_EDGE)));
        gc.fillRoundRect(left, top, roadWidth, roadWidth, corner, corner);
    }

    private static void drawSurfaceTexture(GraphicsContext gc, IntersectionGeometry g) {
        double left = g.cx() - g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double bottom = g.cy() + g.halfRoad();

        long seed = (long) (g.width() * 73856093L) ^ (long) (g.height() * 19349663L);
        Random random = new Random(seed);

        int speckles = (int) Math.max(180, Math.min(1200,
                (g.width() * g.height()) / 2600.0));
        for (int i = 0; i < speckles; i++) {
            double x = random.nextDouble() * g.width();
            double y = random.nextDouble() * g.height();
            if (x < left || x > right) {
                if (y < top || y > bottom) {
                    continue;
                }
            }

            boolean light = random.nextBoolean();
            double alpha = 0.015 + random.nextDouble() * 0.035;
            gc.setFill(light
                    ? Color.web("#6b7382", alpha)
                    : Color.web("#0b0d11", alpha + 0.01));
            double size = Math.max(0.6, (0.7 + random.nextDouble()) * g.scale());
            gc.fillRect(x, y, size, size);
        }

        // Faint wheel-path polishing on each approach.
        double wearWidth = Math.max(1.6, 2.4 * g.scale());
        double tireOffset = Math.max(2.4, 4.2 * g.scale());
        gc.setFill(Color.web("#121419", 0.20));

        for (var direction : com.trafficflow.model.Direction.values()) {
            double laneX = g.laneCenterX(direction);
            double laneY = g.laneCenterY(direction);
            switch (direction) {
                case NORTH -> {
                    gc.fillRect(laneX - tireOffset - wearWidth / 2,
                            0, wearWidth, g.northStopY());
                    gc.fillRect(laneX + tireOffset - wearWidth / 2,
                            0, wearWidth, g.northStopY());
                }
                case SOUTH -> {
                    gc.fillRect(laneX - tireOffset - wearWidth / 2,
                            g.southStopY(), wearWidth, g.height() - g.southStopY());
                    gc.fillRect(laneX + tireOffset - wearWidth / 2,
                            g.southStopY(), wearWidth, g.height() - g.southStopY());
                }
                case WEST -> {
                    gc.fillRect(0, laneY - tireOffset - wearWidth / 2,
                            g.westStopX(), wearWidth);
                    gc.fillRect(0, laneY + tireOffset - wearWidth / 2,
                            g.westStopX(), wearWidth);
                }
                case EAST -> {
                    gc.fillRect(g.eastStopX(), laneY - tireOffset - wearWidth / 2,
                            g.width() - g.eastStopX(), wearWidth);
                    gc.fillRect(g.eastStopX(), laneY + tireOffset - wearWidth / 2,
                            g.width() - g.eastStopX(), wearWidth);
                }
            }
        }

        // Sparse oil staining just before each stop line.
        gc.setFill(Color.web("#0c0e12", 0.16));
        double stainW = Math.max(6.0, 10.0 * g.scale());
        double stainH = Math.max(3.0, 5.0 * g.scale());
        gc.fillOval(g.laneCenterX(com.trafficflow.model.Direction.NORTH) - stainW / 2,
                g.northStopY() - stainH * 2.2, stainW, stainH);
        gc.fillOval(g.laneCenterX(com.trafficflow.model.Direction.SOUTH) - stainW / 2,
                g.southStopY() + stainH * 1.2, stainW, stainH);
        gc.fillOval(g.westStopX() - stainW * 2.2,
                g.laneCenterY(com.trafficflow.model.Direction.WEST) - stainH / 2, stainW, stainH);
        gc.fillOval(g.eastStopX() + stainW * 1.2,
                g.laneCenterY(com.trafficflow.model.Direction.EAST) - stainH / 2, stainW, stainH);
    }

    private static void drawCurbs(GraphicsContext gc, IntersectionGeometry g) {
        double left = g.cx() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double bottom = g.cy() + g.halfRoad();
        double thick = g.curbThickness();
        double line = Math.max(0.8, 1.0 * g.scale());

        // Vertical road, north approach
        drawCurbBand(gc, left - thick, 0, thick, top, true, line);
        drawCurbBand(gc, right, 0, thick, top, false, line);

        // Vertical road, south approach
        drawCurbBand(gc, left - thick, bottom, thick, g.height() - bottom, true, line);
        drawCurbBand(gc, right, bottom, thick, g.height() - bottom, false, line);

        // Horizontal road, west approach
        drawCurbBand(gc, 0, top - thick, left, thick, false, line);
        drawCurbBand(gc, 0, bottom, left, thick, true, line);

        // Horizontal road, east approach
        drawCurbBand(gc, right, top - thick, g.width() - right, thick, false, line);
        drawCurbBand(gc, right, bottom, g.width() - right, thick, true, line);
    }

    private static void drawCurbBand(GraphicsContext gc, double x, double y,
                                     double width, double height, boolean vertical,
                                     double lineWidth) {
        if (width <= 0 || height <= 0) {
            return;
        }
        gc.setFill(CURB);
        gc.fillRect(x, y, width, height);

        gc.setStroke(CURB_HIGHLIGHT);
        gc.setLineWidth(lineWidth);
        if (vertical) {
            gc.strokeLine(x + width * 0.35, y, x + width * 0.35, y + height);
        } else {
            gc.strokeLine(x, y + height * 0.35, x + width, y + height * 0.35);
        }

        gc.setStroke(CURB_SHADOW);
        gc.setLineWidth(lineWidth);
        if (vertical) {
            gc.strokeLine(x + width - lineWidth * 0.5, y,
                    x + width - lineWidth * 0.5, y + height);
        } else {
            gc.strokeLine(x, y + height - lineWidth * 0.5,
                    x + width, y + height - lineWidth * 0.5);
        }
    }

    private static void drawBoundaryLines(GraphicsContext gc, IntersectionGeometry g) {
        double inset = Math.max(2.0, 3.4 * g.scale());
        double lineWidth = Math.max(1.2, 1.8 * g.scale());
        gc.setStroke(Color.web("#e8ebf0", 0.55));
        gc.setLineWidth(lineWidth);
        gc.setLineCap(StrokeLineCap.BUTT);

        double left = g.cx() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double bottom = g.cy() + g.halfRoad();

        double northOuter = g.northCrosswalkOuterY();
        double southOuter = g.southCrosswalkOuterY();
        double westOuter = g.westCrosswalkOuterX();
        double eastOuter = g.eastCrosswalkOuterX();

        gc.strokeLine(left + inset, 0, left + inset, northOuter);
        gc.strokeLine(right - inset, 0, right - inset, northOuter);
        gc.strokeLine(left + inset, southOuter, left + inset, g.height());
        gc.strokeLine(right - inset, southOuter, right - inset, g.height());

        gc.strokeLine(0, top + inset, westOuter, top + inset);
        gc.strokeLine(0, bottom - inset, westOuter, bottom - inset);
        gc.strokeLine(eastOuter, top + inset, g.width(), top + inset);
        gc.strokeLine(eastOuter, bottom - inset, g.width(), bottom - inset);
    }

    private static void drawCenterLines(GraphicsContext gc, IntersectionGeometry g) {
        double offset = Math.max(1.5, 2.2 * g.scale());
        double lineWidth = Math.max(1.2, 1.8 * g.scale());
        gc.setStroke(Color.web("#e7b62b", 0.90));
        gc.setLineWidth(lineWidth);
        gc.setLineCap(StrokeLineCap.BUTT);

        double northOuter = g.northCrosswalkOuterY();
        double southOuter = g.southCrosswalkOuterY();
        double westOuter = g.westCrosswalkOuterX();
        double eastOuter = g.eastCrosswalkOuterX();

        gc.strokeLine(g.cx() - offset, 0, g.cx() - offset, northOuter);
        gc.strokeLine(g.cx() + offset, 0, g.cx() + offset, northOuter);
        gc.strokeLine(g.cx() - offset, southOuter, g.cx() - offset, g.height());
        gc.strokeLine(g.cx() + offset, southOuter, g.cx() + offset, g.height());

        gc.strokeLine(0, g.cy() - offset, westOuter, g.cy() - offset);
        gc.strokeLine(0, g.cy() + offset, westOuter, g.cy() + offset);
        gc.strokeLine(eastOuter, g.cy() - offset, g.width(), g.cy() - offset);
        gc.strokeLine(eastOuter, g.cy() + offset, g.width(), g.cy() + offset);
    }

    private static void drawCrosswalks(GraphicsContext gc, IntersectionGeometry g) {
        double left = g.cx() - g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double width = g.roadWidth();

        // The crosswalk band gets a slightly darker base so the stripes read
        // cleanly without brightening the whole intersection.
        gc.setFill(Color.web("#1a1d23", 0.55));
        gc.fillRect(left, g.northCrosswalkOuterY(), width, g.crosswalkWidth());
        gc.fillRect(left, g.cy() + g.halfRoad(), width, g.crosswalkWidth());
        gc.fillRect(g.westCrosswalkOuterX(), top, g.crosswalkWidth(), width);
        gc.fillRect(g.cx() + g.halfRoad(), top, g.crosswalkWidth(), width);

        drawZebra(gc, left, g.northCrosswalkOuterY(), width, g.crosswalkWidth(), true, g.scale());
        drawZebra(gc, left, g.cy() + g.halfRoad(), width, g.crosswalkWidth(), true, g.scale());
        drawZebra(gc, g.westCrosswalkOuterX(), top, g.crosswalkWidth(), width, false, g.scale());
        drawZebra(gc, g.cx() + g.halfRoad(), top, g.crosswalkWidth(), width, false, g.scale());
    }

    private static void drawZebra(GraphicsContext gc, double x, double y,
                                  double width, double height, boolean horizontal,
                                  double scale) {
        double stripe = Math.max(3.5, 6.8 * scale);
        double gap = Math.max(3.5, 6.6 * scale);
        double inset = Math.max(1.5, 2.4 * scale);

        gc.setFill(CROSSWALK_STRIPE);
        if (horizontal) {
            double barHeight = Math.max(2.0, height - inset * 2);
            for (double sx = x + inset; sx < x + width - inset; sx += stripe + gap) {
                double drawWidth = Math.min(stripe, x + width - inset - sx);
                if (drawWidth <= 0.5) {
                    break;
                }
                gc.fillRect(sx, y + inset, drawWidth, barHeight);
            }
        } else {
            double barWidth = Math.max(2.0, width - inset * 2);
            for (double sy = y + inset; sy < y + height - inset; sy += stripe + gap) {
                double drawHeight = Math.min(stripe, y + height - inset - sy);
                if (drawHeight <= 0.5) {
                    break;
                }
                gc.fillRect(x + inset, sy, barWidth, drawHeight);
            }
        }
    }

    private static void drawStopLines(GraphicsContext gc, IntersectionGeometry g) {
        double lineWidth = Math.max(2.6, 4.4 * g.scale());
        gc.setLineCap(StrokeLineCap.BUTT);

        double left = g.cx() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double bottom = g.cy() + g.halfRoad();

        // A dark under-line gives the stop bar a subtle painted-in depth.
        gc.setStroke(Color.web("#0c0e12", 0.45));
        gc.setLineWidth(lineWidth + Math.max(1.0, 1.2 * g.scale()));
        gc.strokeLine(left, g.northStopY(), g.cx(), g.northStopY());
        gc.strokeLine(g.cx(), g.southStopY(), right, g.southStopY());
        gc.strokeLine(g.westStopX(), g.cy(), g.westStopX(), bottom);
        gc.strokeLine(g.eastStopX(), top, g.eastStopX(), g.cy());

        gc.setStroke(Color.web("#eef1f6", 0.92));
        gc.setLineWidth(lineWidth);
        gc.strokeLine(left, g.northStopY(), g.cx(), g.northStopY());
        gc.strokeLine(g.cx(), g.southStopY(), right, g.southStopY());
        gc.strokeLine(g.westStopX(), g.cy(), g.westStopX(), bottom);
        gc.strokeLine(g.eastStopX(), top, g.eastStopX(), g.cy());
    }

    private static void drawLaneArrows(GraphicsContext gc, IntersectionGeometry g) {
        double distance = Math.max(34.0, 52.0 * g.scale());
        double arrowScale = Math.max(0.72, Math.min(1.35, g.scale()));

        drawCombinedArrow(gc, g.laneCenterX(com.trafficflow.model.Direction.NORTH),
                g.northStopY() - distance, 90.0, arrowScale);
        drawCombinedArrow(gc, g.laneCenterX(com.trafficflow.model.Direction.SOUTH),
                g.southStopY() + distance, 270.0, arrowScale);
        drawCombinedArrow(gc, g.westStopX() - distance,
                g.laneCenterY(com.trafficflow.model.Direction.WEST), 0.0, arrowScale);
        drawCombinedArrow(gc, g.eastStopX() + distance,
                g.laneCenterY(com.trafficflow.model.Direction.EAST), 180.0, arrowScale);
    }

    /**
     * Straight-ahead arrow with a left-turn branch, drawn in the vehicle's local
     * frame (+x is forward, +y is the driver's left).
     */
    private static void drawCombinedArrow(GraphicsContext gc, double x, double y,
                                          double rotation, double scale) {
        gc.save();
        gc.translate(x, y);
        gc.rotate(rotation);
        gc.scale(scale, scale);
        gc.setFill(LANE_ARROW);
        gc.setStroke(LANE_ARROW);
        gc.setLineCap(StrokeLineCap.ROUND);

        // Straight shaft and head
        gc.beginPath();
        gc.moveTo(-11.0, -2.1);
        gc.lineTo(4.0, -2.1);
        gc.lineTo(4.0, -5.4);
        gc.lineTo(12.5, 0.0);
        gc.lineTo(4.0, 5.4);
        gc.lineTo(4.0, 2.1);
        gc.lineTo(-11.0, 2.1);
        gc.closePath();
        gc.fill();

        // Left-turn branch
        gc.setLineWidth(3.4);
        gc.beginPath();
        gc.moveTo(-4.0, 0.0);
        gc.lineTo(2.0, 0.0);
        gc.quadraticCurveTo(2.0, 6.0, 2.0, 8.5);
        gc.stroke();

        gc.beginPath();
        gc.moveTo(2.0, 13.0);
        gc.lineTo(-2.3, 7.2);
        gc.lineTo(6.3, 7.2);
        gc.closePath();
        gc.fill();

        gc.restore();
    }

    private static void drawCrosswalkCurbCuts(GraphicsContext gc, IntersectionGeometry g) {
        double left = g.cx() - g.halfRoad();
        double right = g.cx() + g.halfRoad();
        double top = g.cy() - g.halfRoad();
        double bottom = g.cy() + g.halfRoad();
        double thick = g.curbThickness();

        double northY = g.northCrosswalkOuterY();
        double southY = g.cy() + g.halfRoad();
        double westX = g.westCrosswalkOuterX();
        double eastX = g.cx() + g.halfRoad();

        // Lowered curb ramps at each crosswalk landing.
        gc.setFill(Color.web("#4a5260", 0.85));
        gc.fillRect(left - thick, northY, thick, g.crosswalkWidth());
        gc.fillRect(right, northY, thick, g.crosswalkWidth());
        gc.fillRect(left - thick, southY, thick, g.crosswalkWidth());
        gc.fillRect(right, southY, thick, g.crosswalkWidth());
        gc.fillRect(westX, top - thick, g.crosswalkWidth(), thick);
        gc.fillRect(westX, bottom, g.crosswalkWidth(), thick);
        gc.fillRect(eastX, top - thick, g.crosswalkWidth(), thick);
        gc.fillRect(eastX, bottom, g.crosswalkWidth(), thick);

        // Tactile paving dots on the sidewalk side of each ramp.
        gc.setFill(TACTILE);
        double dot = Math.max(1.0, 1.3 * g.scale());
        drawTactileRow(gc, left - thick * 0.65, northY, g.crosswalkWidth(), true, dot);
        drawTactileRow(gc, right + thick * 0.65, northY, g.crosswalkWidth(), true, dot);
        drawTactileRow(gc, left - thick * 0.65, southY, g.crosswalkWidth(), true, dot);
        drawTactileRow(gc, right + thick * 0.65, southY, g.crosswalkWidth(), true, dot);
        drawTactileRow(gc, westX, top - thick * 0.65, g.crosswalkWidth(), false, dot);
        drawTactileRow(gc, westX, bottom + thick * 0.65, g.crosswalkWidth(), false, dot);
        drawTactileRow(gc, eastX, top - thick * 0.65, g.crosswalkWidth(), false, dot);
        drawTactileRow(gc, eastX, bottom + thick * 0.65, g.crosswalkWidth(), false, dot);
    }

    private static void drawTactileRow(GraphicsContext gc, double x, double y,
                                       double span, boolean verticalSpan, double dot) {
        double step = dot * 3.0;
        if (verticalSpan) {
            for (double d = 0; d < span; d += step) {
                gc.fillOval(x - dot / 2, y + d, dot, dot);
            }
        } else {
            for (double d = 0; d < span; d += step) {
                gc.fillOval(x + d, y - dot / 2, dot, dot);
            }
        }
    }

    private static void drawDirectionLabels(GraphicsContext gc, IntersectionGeometry g) {
        double scale = g.scale();
        gc.setFill(LABEL_COLOR);
        gc.setFont(javafx.scene.text.Font.font("Segoe UI",
                javafx.scene.text.FontWeight.BOLD, Math.max(9.0, 11.0 * scale)));

        // Labels sit on the sidewalks beside each approach, never in a lane.
        gc.setTextAlign(javafx.scene.text.TextAlignment.RIGHT);
        gc.fillText("NORTH APPROACH",
                g.cx() - g.halfRoad() - 10.0 * scale,
                Math.max(18.0 * scale, g.cy() - g.halfRoad() - 100.0 * scale));

        gc.setTextAlign(javafx.scene.text.TextAlignment.LEFT);
        gc.fillText("SOUTH APPROACH",
                g.cx() + g.halfRoad() + 10.0 * scale,
                Math.min(g.height() - 18.0 * scale,
                        g.cy() + g.halfRoad() + 110.0 * scale));

        gc.fillText("WEST APPROACH",
                10.0 * scale,
                g.cy() - g.halfRoad() - 14.0 * scale);

        gc.setTextAlign(javafx.scene.text.TextAlignment.RIGHT);
        gc.fillText("EAST APPROACH",
                g.width() - 10.0 * scale,
                g.cy() - g.halfRoad() - 14.0 * scale);
    }
}
