package com.heapgame;

import javafx.animation.FillTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Group;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * ArrayDragNode — a draggable value token that lives in {@link ShuffledArrayView}.
 *
 * <p>Mirrors {@link DragNode} in behaviour but carries different semantics:
 * instead of a {@code heapIndex} (its position in a valid heap), it carries
 * the raw {@code value} it represents. The correct destination is a
 * {@link TreeSlot} whose {@code expectedValue} matches this node's value.
 *
 * <p>Drag mechanics are identical to {@link DragNode} — translate delta on
 * {@code MOUSE_DRAGGED}, snap-back or lock on release. All handlers are
 * registered via {@code addEventHandler} so external controllers can stack
 * their own handlers without replacing these.
 *
 * <p>Visual states:
 * <pre>
 *   DEFAULT   — light fill, gray stroke
 *   DRAGGING  — blue ring, drop shadow, raised to front
 *   CORRECT   — green fill, locked permanently
 *   WRONG     — red flash, then snap back to home
 * </pre>
 *
 * Usage:
 * <pre>
 *   ArrayDragNode node = new ArrayDragNode(42);
 *   node.setHomePosition(cx, cy);
 *   shuffledArrayGroup.getChildren().add(node);
 * </pre>
 */
public class ArrayDragNode extends Group {

    // ── Layout ────────────────────────────────────────────────────────────────

    /** Matches DragNode.RADIUS and IndexSlot.RADIUS for visual consistency. */
    public static final double RADIUS = DragNode.RADIUS;

    // ── Colours ───────────────────────────────────────────────────────────────

    private static final Color COLOR_DEFAULT_FILL   = Color.web("#f5f5f5");
    private static final Color COLOR_DEFAULT_STROKE = Color.web("#555555");
    private static final Color COLOR_DRAG_FILL      = Color.web("#e3edf9");
    private static final Color COLOR_DRAG_STROKE    = Color.web("#2979ff");
    private static final Color COLOR_CORRECT_FILL   = Color.web("#c8f5d0");
    private static final Color COLOR_CORRECT_STROKE = Color.web("#2e7d32");
    private static final Color COLOR_WRONG_FILL     = Color.web("#ffd6d6");
    private static final Color COLOR_WRONG_STROKE   = Color.web("#c62828");

    // ── State ─────────────────────────────────────────────────────────────────

    /** The integer value this token represents. */
    private final int value;

    /** True after markCorrect() — node no longer responds to drag. */
    private boolean locked = false;

    // ── Home position ─────────────────────────────────────────────────────────

    private double homeX = 0;
    private double homeY = 0;

    // ── Drag bookkeeping ──────────────────────────────────────────────────────

    private double dragStartSceneX;
    private double dragStartSceneY;
    private double dragStartTranslateX;
    private double dragStartTranslateY;

    // ── JavaFX nodes ──────────────────────────────────────────────────────────

    private final Circle circle;
    private final Text   label;
    private final DropShadow dragShadow;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param value the integer value this token represents
     */
    public ArrayDragNode(int value) {
        this.value = value;

        // ── Circle ────────────────────────────────────────────────────────────
        circle = new Circle(RADIUS);
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);

        // ── Drop shadow ───────────────────────────────────────────────────────
        dragShadow = new DropShadow();
        dragShadow.setRadius(12);
        dragShadow.setOffsetY(4);
        dragShadow.setColor(Color.rgb(0, 0, 0, 0.25));

        // ── Label ─────────────────────────────────────────────────────────────
        label = new Text(String.valueOf(value));
        label.setFont(Font.font("System", FontWeight.BOLD, 15));
        label.setFill(Color.web("#222222"));
        label.setTextAlignment(TextAlignment.CENTER);
        label.setX(-label.getLayoutBounds().getWidth() / 2.0);
        label.setY(label.getLayoutBounds().getHeight() / 4.0);

        getChildren().addAll(circle, label);
        setStyle("-fx-cursor: hand;");

        wireDragHandlers();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drag handler wiring
    // ─────────────────────────────────────────────────────────────────────────

    private void wireDragHandlers() {
        addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            if (locked) return;
            dragStartSceneX     = e.getSceneX();
            dragStartSceneY     = e.getSceneY();
            dragStartTranslateX = getTranslateX();
            dragStartTranslateY = getTranslateY();
            toFront();
            startDrag();
            e.consume();
        });

        addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            if (locked) return;
            setTranslateX(dragStartTranslateX + (e.getSceneX() - dragStartSceneX));
            setTranslateY(dragStartTranslateY + (e.getSceneY() - dragStartSceneY));
            e.consume();
        });

        // MOUSE_RELEASED wired externally by HeapifyController
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Visual state methods
    // ─────────────────────────────────────────────────────────────────────────

    /** Blue ring + shadow applied on press. Also callable externally. */
    public void startDrag() {
        circle.setFill(COLOR_DRAG_FILL);
        circle.setStroke(COLOR_DRAG_STROKE);
        circle.setEffect(dragShadow);
    }

    /** Restore default appearance and animate back to home position. */
    public void snapBack() {
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setEffect(null);

        TranslateTransition snap = new TranslateTransition(Duration.millis(280), this);
        snap.setToX(0);
        snap.setToY(0);
        snap.play();
    }

    /** Lock in place with green fill — called after a correct drop. */
    public void markCorrect() {
        locked = true;
        circle.setEffect(null);
        setStyle("-fx-cursor: default;");

        FillTransition ft = new FillTransition(Duration.millis(300), circle);
        ft.setToValue(COLOR_CORRECT_FILL);
        ft.play();

        circle.setStroke(COLOR_CORRECT_STROKE);
        label.setFill(Color.web("#1b5e20"));
    }

    /** Red flash then snap back — called after an incorrect drop. */
    public void flashWrong() {
        circle.setFill(COLOR_WRONG_FILL);
        circle.setStroke(COLOR_WRONG_STROKE);
        circle.setEffect(null);

        FillTransition redHold = new FillTransition(Duration.millis(350), circle);
        redHold.setFromValue(COLOR_WRONG_FILL);
        redHold.setToValue(COLOR_WRONG_FILL);
        redHold.setOnFinished(e -> snapBack());
        redHold.play();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Home position
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Positions this node at (x, y) in the parent's coordinate space and
     * resets translate offsets to zero. Call from ShuffledArrayView after layout.
     */
    public void setHomePosition(double x, double y) {
        homeX = x;
        homeY = y;
        setLayoutX(x);
        setLayoutY(y);
        setTranslateX(0);
        setTranslateY(0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Scene-centre helpers
    // ─────────────────────────────────────────────────────────────────────────

    /** Scene-space X of this node's centre. Used by HeapifyController for hit-testing. */
    public double getSceneCenterX() { return localToScene(0, 0).getX(); }

    /** Scene-space Y of this node's centre. */
    public double getSceneCenterY() { return localToScene(0, 0).getY(); }

    // ─────────────────────────────────────────────────────────────────────────
    // Getters
    // ─────────────────────────────────────────────────────────────────────────

    /** The integer value this token represents. */
    public int getValue()     { return value; }

    /** True after markCorrect() has been called. */
    public boolean isLocked() { return locked; }

    public double getHomeX()  { return homeX; }
    public double getHomeY()  { return homeY; }
}
