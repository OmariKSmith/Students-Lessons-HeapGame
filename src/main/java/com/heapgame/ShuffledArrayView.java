package com.heapgame;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * ShuffledArrayView — a horizontal strip of draggable {@link ArrayDragNode}s
 * displayed in a randomised order.
 *
 * <p>This is the source of drag tokens for the Heapify game mode — the inverse
 * role of {@link GameHeapView}, which is the drop target in the original game.
 *
 * <p>The values supplied at construction time are shuffled before layout so
 * the player cannot trivially read off heap order from left to right. Each
 * value gets one {@link ArrayDragNode}, positioned at a slot in the strip.
 *
 * <p>Layout model:
 * <pre>
 *   |←─────────────── viewWidth ──────────────────→|
 *   | [node] [node] [node] ... [node]               |
 *   ← SIDE_PAD →                       ← SIDE_PAD →
 *   Node centre cx = SIDE_PAD + spacing * (i + 0.5)
 * </pre>
 *
 * Usage:
 * <pre>
 *   List&lt;Integer&gt; values = heap.getArray();  // will be shuffled internally
 *   ShuffledArrayView src = new ShuffledArrayView(values, 640);
 *   for (ArrayDragNode n : src.getDragNodes()) {
 *       n.addEventHandler(MouseEvent.MOUSE_RELEASED, e -> controller.handleDrop(n));
 *   }
 * </pre>
 */
public class ShuffledArrayView extends Group {

    // ── Layout constants ──────────────────────────────────────────────────────

    private static final double SLOT_CY    = 50.0;
    private static final double BASELINE_Y = SLOT_CY + ArrayDragNode.RADIUS + 6.0;
    private static final double SIDE_PAD   = 20.0;
    private static final double HEADER_Y   = 16.0;

    // ── Colours ───────────────────────────────────────────────────────────────

    private static final Color HEADER_COLOR   = Color.web("#888888");
    private static final Color BASELINE_COLOR = Color.web("#cccccc");

    // ── State ─────────────────────────────────────────────────────────────────

    /** Drag nodes in their shuffled display order. */
    private final List<ArrayDragNode> dragNodes = new ArrayList<>();

    private final double viewWidth;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param values    heap values to display (will be shuffled internally)
     * @param viewWidth available pixel width for the strip
     */
    public ShuffledArrayView(List<Integer> values, double viewWidth) {
        this.viewWidth = viewWidth;

        // Shuffle a copy — don't mutate the caller's list
        List<Integer> shuffled = new ArrayList<>(values);
        Collections.shuffle(shuffled, new Random());

        drawHeader(shuffled.size());
        buildDragNodes(shuffled);
        drawBaseline();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Build steps
    // ─────────────────────────────────────────────────────────────────────────

    private void drawHeader(int size) {
        Text header = new Text("unordered values  [ " + size + " ]");
        header.setFont(Font.font("System", FontWeight.NORMAL, 12));
        header.setFill(HEADER_COLOR);
        header.setX(SIDE_PAD);
        header.setY(HEADER_Y);
        header.setMouseTransparent(true);
        getChildren().add(header);
    }

    /**
     * Creates one {@link ArrayDragNode} per value and positions them evenly
     * across the available width.
     */
    private void buildDragNodes(List<Integer> shuffled) {
        int n = shuffled.size();
        double usable  = viewWidth - 2 * SIDE_PAD;
        double spacing = usable / n;

        for (int i = 0; i < n; i++) {
            double cx = SIDE_PAD + spacing * (i + 0.5);
            ArrayDragNode node = new ArrayDragNode(shuffled.get(i));
            node.setHomePosition(cx, SLOT_CY);
            dragNodes.add(node);
            getChildren().add(node);
        }
    }

    private void drawBaseline() {
        Line base = new Line(SIDE_PAD, BASELINE_Y, viewWidth - SIDE_PAD, BASELINE_Y);
        base.setStroke(BASELINE_COLOR);
        base.setStrokeWidth(1.0);
        base.setMouseTransparent(true);
        getChildren().add(base);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable view of all drag nodes in their shuffled order.
     * {@link com.heapgame.controller.HeapifyController} iterates this to wire
     * {@code MOUSE_RELEASED} handlers.
     */
    public List<ArrayDragNode> getDragNodes() {
        return Collections.unmodifiableList(dragNodes);
    }

    /**
     * Pixel height of this view — used by HeapifyApp for scene layout.
     */
    public double computedHeight() {
        return BASELINE_Y + ArrayDragNode.RADIUS + 10.0;
    }
}
