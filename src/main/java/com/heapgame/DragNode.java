package com.heapgame;

import javafx.animation.FillTransition;
import javafx.animation.ParallelTransition;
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
 * DragNode — a draggable heap node rendered as a Circle with a centered value label.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Display a heap value and its 0-based heap-array index.</li>
 *   <li>Track mouse press/drag/release for free dragging across the scene.</li>
 *   <li>Expose visual-state methods called by GameController:
 *       {@link #startDrag()}, {@link #snapBack()}, {@link #markCorrect()},
 *       {@link #flashWrong()}.</li>
 *   <li>Remember its home position so it can snap back after a failed drop.</li>
 * </ul>
 *
 * <p>GameController wires the {@code onMouseReleased} drop-validation logic externally
 * so this class stays a pure view with no knowledge of GameHeapView or heap rules.
 *
 * Usage:
 * <pre>
 *   DragNode node = new DragNode(42, 3);  // value=42, heapIndex=3
 *   node.setHomePosition(centerX, centerY);
 *   treeGroup.getChildren().add(node);
 * </pre>
 */
public class DragNode extends Group {

    // ── Layout constants ──────────────────────────────────────────────────────

    /** Radius of the node circle in pixels. */
    public static final double RADIUS = 28.0;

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

    /** The value this node represents (shown as its label). */
    private final int value;

    /**
     * 0-based position of this value in the backing heap array.
     * Used by GameController to verify a drop against the matching IndexSlot.
     */
    private final int heapIndex;

    /** Whether the node has been correctly placed and should no longer be draggable. */
    private boolean locked = false;

    // ── Home position (set by HeapTreeView after layout) ──────────────────────

    private double homeX = 0;
    private double homeY = 0;

    // ── Drag bookkeeping ──────────────────────────────────────────────────────

    /** Scene-space X where the mouse pressed down, used to compute delta. */
    private double dragStartSceneX;
    /** Scene-space Y where the mouse pressed down. */
    private double dragStartSceneY;
    /** translateX value at drag start, so we add delta on top of prior translation. */
    private double dragStartTranslateX;
    /** translateY value at drag start. */
    private double dragStartTranslateY;

    // ── JavaFX nodes ─────────────────────────────────────────────────────────

    private final Circle circle;
    private final Text   label;

    // ── Drop shadow effect (applied while dragging) ───────────────────────────

    private final DropShadow dragShadow;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param value     the integer value stored at this heap position
     * @param heapIndex 0-based index in the heap's backing array
     */
    public DragNode(int value, int heapIndex) {
        this.value     = value;
        this.heapIndex = heapIndex;

        // ── Circle ────────────────────────────────────────────────────────────
        circle = new Circle(RADIUS);
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setStrokeWidth(2.0);

        // ── Drop shadow (hidden by default) ───────────────────────────────────
        dragShadow = new DropShadow();
        dragShadow.setRadius(12);
        dragShadow.setOffsetY(4);
        dragShadow.setColor(Color.rgb(0, 0, 0, 0.25));

        // ── Label ─────────────────────────────────────────────────────────────
        label = new Text(String.valueOf(value));
        label.setFont(Font.font("System", FontWeight.BOLD, 15));
        label.setFill(Color.web("#222222"));
        label.setTextAlignment(TextAlignment.CENTER);
        // Centre the text inside the circle
        label.setX(-label.getLayoutBounds().getWidth() / 2.0);
        label.setY(label.getLayoutBounds().getHeight() / 4.0);

        getChildren().addAll(circle, label);

        // ── Cursor ────────────────────────────────────────────────────────────
        setStyle("-fx-cursor: hand;");

        // ── Drag handlers ─────────────────────────────────────────────────────
        wireDragHandlers();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drag handler wiring
    // ─────────────────────────────────────────────────────────────────────────

    private void wireDragHandlers() {

        // addEventHandler (not setOnMousePressed/Dragged) so that GameController
        // can attach its own handlers via setOn* or addEventHandler without
        // accidentally replacing the translate logic here.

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
            double dx = e.getSceneX() - dragStartSceneX;
            double dy = e.getSceneY() - dragStartSceneY;
            setTranslateX(dragStartTranslateX + dx);
            setTranslateY(dragStartTranslateY + dy);
            e.consume();
        });

        // MOUSE_RELEASED is left to GameController (attached via addEventHandler
        // on each DragNode after construction) so drop-validation stays in one place.
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Visual state methods (called by GameController)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Apply dragging visual: blue ring + drop shadow.
     * Called automatically on mouse-press; also available externally.
     */
    public void startDrag() {
        circle.setFill(COLOR_DRAG_FILL);
        circle.setStroke(COLOR_DRAG_STROKE);
        circle.setEffect(dragShadow);
    }

    /**
     * Revert to default appearance and animate the node back to its home
     * position. Called by GameController after an incorrect drop.
     */
    public void snapBack() {
        // Restore default look first
        circle.setFill(COLOR_DEFAULT_FILL);
        circle.setStroke(COLOR_DEFAULT_STROKE);
        circle.setEffect(null);

        // Animate back to home (translateX/Y = 0 means "at home position")
        TranslateTransition snap = new TranslateTransition(Duration.millis(280), this);
        snap.setToX(0);
        snap.setToY(0);
        snap.play();
    }

    /**
     * Lock the node in its current position and apply the green "correct"
     * colour. Called by GameController after a successful drop.
     */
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

    /**
     * Flash red briefly to signal a wrong drop, then snap back.
     * GameController calls this when the node is released over the wrong slot
     * or over empty space.
     */
    public void flashWrong() {
        // Turn red
        circle.setFill(COLOR_WRONG_FILL);
        circle.setStroke(COLOR_WRONG_STROKE);
        circle.setEffect(null);

        // Hold red for 350 ms, then snap back via FillTransition into snapBack()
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
     * Record the node's resting centre in its parent's coordinate space.
     * HeapTreeView calls this after computing tree layout.
     * The node is then positioned by setting {@code layoutX = homeX} and
     * {@code layoutY = homeY}; translate offsets start at 0.
     *
     * @param x centre-X in parent coordinates
     * @param y centre-Y in parent coordinates
     */
    public void setHomePosition(double x, double y) {
        homeX = x;
        homeY = y;
        setLayoutX(x);
        setLayoutY(y);
        // Reset any translation from a previous game
        setTranslateX(0);
        setTranslateY(0);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Convenience: current scene-centre of the node
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the scene-space X coordinate of this node's centre.
     * Used by GameController for hit-testing against IndexSlot bounds.
     */
    public double getSceneCenterX() {
        return localToScene(0, 0).getX();
    }

    /**
     * Returns the scene-space Y coordinate of this node's centre.
     */
    public double getSceneCenterY() {
        return localToScene(0, 0).getY();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Getters
    // ─────────────────────────────────────────────────────────────────────────

    /** The integer value displayed by this node. */
    public int getValue()     { return value; }

    /** 0-based heap-array index — used by GameController for drop validation. */
    public int getHeapIndex() { return heapIndex; }

    /** True after {@link #markCorrect()} has been called. */
    public boolean isLocked() { return locked; }

    public double getHomeX()  { return homeX; }
    public double getHomeY()  { return homeY; }
}
