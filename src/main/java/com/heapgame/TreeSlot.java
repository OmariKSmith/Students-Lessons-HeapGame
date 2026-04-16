package com.heapgame;

import javafx.animation.FillTransition;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.util.Duration;

/**
 * TreeSlot — a drop-target circle positioned at a specific node location in
 * {@link HeapifyTreeView}.
 *
 * <p>Each slot knows the exact value that belongs there, derived from the
 * canonical heap array built by {@link com.heapgame.controller.HeapifyController}.
 * Because the controller always inserts values in sorted order before building
 * the heap, the resulting array is deterministic for any given value set —
 * so {@code expectedValue} is always unambiguous.
 *
 * <p>Validation in {@link com.heapgame.controller.HeapifyController} is a
 * simple equality check: {@code dragNode.getValue() == slot.getExpectedValue()}.
 *
 * <p>Visual states:
 * <pre>
 *   DEFAULT   — dashed gray circle, "?" label inside
 *   HIGHLIGHT — blue dashed circle (hover proximity hint)
 *   CORRECT   — solid green fill, placed value replaces "?"
 * </pre>
 *
 * Usage:
 * <pre>
 *   TreeSlot slot = new TreeSlot(2, 46); // heapIndex=2, expectedValue=46
 *   slot.setSlotPosition(cx, cy);
 *   heapifyTreeGroup.getChildren().add(slot);
 * </pre>
 */
public class TreeSlot extends Group {

    // ── Layout ────────────────────────────────────────────────────────────────

    /** Matches DragNode.RADIUS for consistent visual sizing. */
    public static final double RADIUS = DragNode.RADIUS;

    // ── Colours ───────────────────────────────────────────────────────────────

    private static final Color COLOR_DEFAULT_FILL     = Color.TRANSPARENT;
    private static final Color COLOR_DEFAULT_STROKE   = Color.web("#bbbbbb");
    private static final Color COLOR_HIGHLIGHT_STROKE = Color.web("#2979ff");
    private static final Color COLOR_CORRECT_FILL     = Color.web("#c8f5d0");
    private static final Color COLOR_CORRECT_STROKE   = Color.web("#2e7d32");
    private static final Color COLOR_PLACEHOLDER      = Color.web("#cccccc");
    private static final Color COLOR_CORRECT_LABEL    = Color.web("#1b5e20");

    // ── Dash pattern ──────────────────────────────────────────────────────────

    private static final double DASH_LENGTH = 6.0;
    private static final double DASH_GAP    = 4.0;

    // ── State ─────────────────────────────────────────────────────────────────

    /** 0-based position in the heap array this slot occupies. */
    private final int heapIndex;

    /**
     * The value that must be dropped here for a correct placement.
     * Comes directly from the canonical heap array at index {@link #heapIndex}.
     */
    private final int expectedValue;

    /** True after markCorrect() — no further state changes accepted. */
    private boolean locked = false;

    // ── JavaFX nodes ──────────────────────────────────────────────────────────

    private final Circle circle;

    /** Shows "?" when empty; replaced with the placed value on correct drop. */
    private final Text innerLabel;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param heapIndex     0-based position in the heap array
     * @param expectedValue the value that must be dropped here
     */
    public TreeSlot(int heapIndex, int expectedValue) {
        this.heapIndex     = heapIndex;
        this.expectedValue = expectedValue;

        // ── Circle ────────────────────────────────────────────────────────────
        circle = new Circle(RADIUS);
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);
        circle.setStrokeLineCap(StrokeLineCap.ROUND);
        circle.getStrokeDashArray().addAll(DASH_LENGTH, DASH_GAP);

        // ── Inner placeholder label ───────────────────────────────────────────
        innerLabel = new Text("?");
        innerLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        innerLabel.setFill(COLOR_PLACEHOLDER);
        centerInnerLabel();

        // Slots must not consume mouse events meant for ArrayDragNodes
        setMouseTransparent(true);

        getChildren().addAll(circle, innerLabel);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Positioning
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Places this slot so its circle is centred at (x, y) in the parent's
     * coordinate space. Called by HeapifyTreeView during layout.
     */
    public void setSlotPosition(double x, double y) {
        setLayoutX(x);
        setLayoutY(y);
        centerInnerLabel();
    }

    /** Centres the inner label at the circle's local origin. */
    private void centerInnerLabel() {
        double w = innerLabel.getLayoutBounds().getWidth();
        double h = innerLabel.getLayoutBounds().getHeight();
        innerLabel.setX(-w / 2.0);
        innerLabel.setY(h / 4.0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Hit testing
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns {@code true} if the given scene-space point falls within this
     * slot's circle. HeapifyController passes the dropped
     * {@link ArrayDragNode}'s scene centre here on mouse-release.
     */
    public boolean containsScenePoint(double sceneX, double sceneY) {
        javafx.geometry.Point2D local = sceneToLocal(sceneX, sceneY);
        return Math.hypot(local.getX(), local.getY()) <= RADIUS;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Visual state methods
    // ─────────────────────────────────────────────────────────────────────────

    /** Blue highlight on hover proximity. */
    public void highlight() {
        if (locked) return;
        circle.setStroke(COLOR_HIGHLIGHT_STROKE);
        circle.setStrokeWidth(2.5);
    }

    /** Revert to default gray stroke. */
    public void unhighlight() {
        if (locked) return;
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);
    }

    /**
     * Lock the slot green and replace the "?" with the placed value.
     * Called by HeapifyController after a correct drop.
     *
     * @param placedValue the value to display inside the circle
     */
    public void markCorrect(int placedValue) {
        if (locked) return;
        locked = true;

        circle.getStrokeDashArray().clear();
        circle.setStrokeWidth(2.0);
        circle.setStroke(COLOR_CORRECT_STROKE);

        FillTransition ft = new FillTransition(Duration.millis(300), circle);
        ft.setFromValue(COLOR_DEFAULT_FILL);
        ft.setToValue(COLOR_CORRECT_FILL);
        ft.play();

        innerLabel.setText(String.valueOf(placedValue));
        innerLabel.setFont(Font.font("System", FontWeight.BOLD, 15));
        innerLabel.setFill(COLOR_CORRECT_LABEL);
        centerInnerLabel();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Getters
    // ─────────────────────────────────────────────────────────────────────────

    /** 0-based heap-array position this slot occupies. */
    public int getHeapIndex()     { return heapIndex; }

    /** The value the player must drop here for a correct placement. */
    public int getExpectedValue() { return expectedValue; }

    /** True after markCorrect() has been called. */
    public boolean isLocked()     { return locked; }
}