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
 * IndexSlot — a single drop-target cell in the GameHeapView array strip.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Render an empty circle with a dashed stroke as a visual placeholder.</li>
 *   <li>Show the 0-based slot index as a small subscript label beneath the circle.</li>
 *   <li>Expose {@link #containsScenePoint(double, double)} so GameController can
 *       hit-test a dropped DragNode against this slot without any coordinate math
 *       leaking into the controller.</li>
 *   <li>Expose {@link #markCorrect()} to fill green and lock when a correct node
 *       is dropped, and {@link #highlight()} / {@link #unhighlight()} so the
 *       controller can hint the player which slot is being hovered.</li>
 * </ul>
 *
 * <p>Visual states:
 * <pre>
 *   DEFAULT   — light-gray dashed circle, dark index label
 *   HIGHLIGHT — blue dashed circle (hover proximity hint)
 *   CORRECT   — solid green fill, green stroke, locked permanently
 * </pre>
 *
 * <p>Usage:
 * <pre>
 *   IndexSlot slot = new IndexSlot(3);   // slot at heap index 3
 *   slot.setSlotPosition(centerX, centerY);
 *   gameHeapGroup.getChildren().add(slot);
 * </pre>
 */
public class IndexSlot extends Group {

    // ── Layout ────────────────────────────────────────────────────────────────

    /** Must match DragNode.RADIUS so the circles are the same size. */
    public static final double RADIUS = DragNode.RADIUS;

    /** Vertical offset from circle centre to index label baseline. */
    private static final double LABEL_OFFSET_Y = RADIUS + 16.0;

    // ── Colours ───────────────────────────────────────────────────────────────

    private static final Color COLOR_DEFAULT_FILL      = Color.TRANSPARENT;
    private static final Color COLOR_DEFAULT_STROKE    = Color.web("#bbbbbb");
    private static final Color COLOR_HIGHLIGHT_STROKE  = Color.web("#2979ff");
    private static final Color COLOR_CORRECT_FILL      = Color.web("#c8f5d0");
    private static final Color COLOR_CORRECT_STROKE    = Color.web("#2e7d32");
    private static final Color COLOR_LABEL_DEFAULT     = Color.web("#777777");
    private static final Color COLOR_LABEL_CORRECT     = Color.web("#1b5e20");

    // ── Dash pattern for the placeholder circle ───────────────────────────────

    private static final double DASH_LENGTH = 6.0;
    private static final double DASH_GAP    = 4.0;

    // ── State ─────────────────────────────────────────────────────────────────

    /** 0-based position in the heap array this slot corresponds to. */
    private final int slotIndex;

    /** True after markCorrect() — rejects further state changes. */
    private boolean locked = false;

    // ── JavaFX nodes ──────────────────────────────────────────────────────────

    private final Circle circle;
    private final Text   indexLabel;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param slotIndex 0-based heap-array index this slot represents
     */
    public IndexSlot(int slotIndex) {
        this.slotIndex = slotIndex;

        // ── Circle ────────────────────────────────────────────────────────────
        circle = new Circle(RADIUS);
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);
        circle.setStrokeLineCap(StrokeLineCap.ROUND);
        circle.getStrokeDashArray().addAll(DASH_LENGTH, DASH_GAP);

        // ── Index label ───────────────────────────────────────────────────────
        indexLabel = new Text(String.valueOf(slotIndex));
        indexLabel.setFont(Font.font("System", FontWeight.NORMAL, 12));
        indexLabel.setFill(COLOR_LABEL_DEFAULT);
        // Centre label horizontally beneath circle
        centerLabel();

        // Slots are visual targets only — they must not consume mouse events
        // meant for DragNodes passing over them.
        setMouseTransparent(true);

        getChildren().addAll(circle, indexLabel);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Positioning
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Places this slot so its circle is centred at (x, y) in the parent's
     * coordinate space. Call this from GameHeapView during layout.
     *
     * @param x centre-X in parent coordinates
     * @param y centre-Y in parent coordinates
     */
    public void setSlotPosition(double x, double y) {
        setLayoutX(x);
        setLayoutY(y);
        centerLabel();
    }

    /**
     * Horizontally centres the index label below the circle.
     * Must be re-called after any font/text change because
     * {@link Text#getLayoutBounds()} only updates after layout.
     */
    private void centerLabel() {
        double labelWidth = indexLabel.getLayoutBounds().getWidth();
        indexLabel.setX(-labelWidth / 2.0);
        indexLabel.setY(LABEL_OFFSET_Y);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Hit testing
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns {@code true} if the given scene-space point falls within this
     * slot's circle. GameController passes {@link DragNode#getSceneCenterX()}
     * and {@link DragNode#getSceneCenterY()} here on mouse-release.
     *
     * <p>Uses scene-to-local conversion so the result is correct regardless of
     * where GameHeapView is positioned or translated on the scene graph.
     *
     * @param sceneX scene-space X (e.g. from DragNode.getSceneCenterX())
     * @param sceneY scene-space Y (e.g. from DragNode.getSceneCenterY())
     * @return true if the point is inside the circle (distance ≤ RADIUS)
     */
    public boolean containsScenePoint(double sceneX, double sceneY) {
        // Convert the scene point into this Group's local coordinate space
        // (accounts for layoutX/Y, translateX/Y, any parent transforms)
        javafx.geometry.Point2D local = sceneToLocal(sceneX, sceneY);
        // Circle is centred at local origin (0, 0)
        double dist = Math.hypot(local.getX(), local.getY());
        return dist <= RADIUS;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Visual state methods
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Highlight this slot with a blue dashed stroke to indicate the dragged
     * node is hovering nearby. Called by GameController on drag-over proximity.
     */
    public void highlight() {
        if (locked) return;
        circle.setStroke(COLOR_HIGHLIGHT_STROKE);
        circle.setStrokeWidth(2.5);
    }

    /**
     * Revert to the default gray dashed stroke. Called by GameController when
     * the drag moves away from this slot.
     */
    public void unhighlight() {
        if (locked) return;
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);
    }

    /**
     * Permanently fill this slot green to indicate a correct placement.
     * After this call the slot is locked and ignores all further state changes.
     * The solid green fill replaces the dashed stroke.
     */
    public void markCorrect() {
        if (locked) return;
        locked = true;

        // Switch from dashed to solid stroke
        circle.getStrokeDashArray().clear();
        circle.setStrokeWidth(2.0);
        circle.setStroke(COLOR_CORRECT_STROKE);

        FillTransition ft = new FillTransition(Duration.millis(300), circle);
        ft.setFromValue(COLOR_DEFAULT_FILL);
        ft.setToValue(COLOR_CORRECT_FILL);
        ft.play();

        indexLabel.setFill(COLOR_LABEL_CORRECT);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Getters
    // ─────────────────────────────────────────────────────────────────────────

    /** 0-based heap-array index this slot corresponds to. */
    public int getSlotIndex() { return slotIndex; }

    /** True after {@link #markCorrect()} has been called. */
    public boolean isLocked() { return locked; }
}