package com.heapgame;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * HeapifyTreeView — renders the binary-tree skeleton of drop targets for the
 * Heapify game mode.
 *
 * <p>The inverse of {@link HeapTreeView}: instead of placing draggable
 * {@link DragNode}s at computed tree positions, this view places empty
 * {@link TreeSlot}s — the player drags values from {@link ShuffledArrayView}
 * into the correct slot.
 *
 * <p>Each {@link TreeSlot} is constructed with its {@code heapIndex} and
 * {@code expectedValue} taken directly from the canonical heap array.
 * Because {@link com.heapgame.controller.HeapifyController} always builds
 * the heap from values inserted in sorted order, the array is deterministic
 * and every slot has exactly one correct answer.
 *
 * <p>Layout algorithm mirrors {@link HeapTreeView}:
 * <pre>
 *   level d has 2^d nodes.
 *   node i: level = floor(log2(i+1)),  posInLevel = i - (2^level - 1)
 *   cx[i]  = (viewWidth / 2^level) * (posInLevel + 0.5)
 *   cy[i]  = TOP_PAD + level * V_GAP
 * </pre>
 *
 * <p>Edges are drawn before slots so they render beneath the circles.
 *
 * Usage:
 * <pre>
 *   List&lt;Integer&gt; heapArray = heap.getArray();
 *   HeapifyTreeView tree = new HeapifyTreeView(heapArray, 640);
 *   // HeapifyController wires drop handlers via tree.getTreeSlots()
 * </pre>
 */
public class HeapifyTreeView extends Group {

    // ── Layout constants ──────────────────────────────────────────────────────

    private static final double V_GAP   = 80.0;
    private static final double TOP_PAD = 50.0;

    // ── Edge style ────────────────────────────────────────────────────────────

    private static final Color  EDGE_COLOR        = Color.web("#aaaaaa");
    private static final double EDGE_STROKE_WIDTH = 1.5;

    // ── State ─────────────────────────────────────────────────────────────────

    /** One slot per heap-array position; index 0 = root. */
    private final List<TreeSlot> treeSlots = new ArrayList<>();

    private final double[] cx;
    private final double[] cy;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param heapArray canonical heap array — index i holds the expected value
     *                  for that tree position
     * @param viewWidth pixel width for layout
     */
    public HeapifyTreeView(List<Integer> heapArray, double viewWidth) {
        int n = heapArray.size();
        cx = new double[n];
        cy = new double[n];

        computePositions(n, viewWidth);
        drawEdges(n);
        buildSlots(heapArray);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Layout
    // ─────────────────────────────────────────────────────────────────────────

    private void computePositions(int n, double viewWidth) {
        for (int i = 0; i < n; i++) {
            int level        = levelOf(i);
            int nodesAtLevel = 1 << level;
            int posInLevel   = i - (nodesAtLevel - 1);
            double segWidth  = viewWidth / nodesAtLevel;
            cx[i] = segWidth * (posInLevel + 0.5);
            cy[i] = TOP_PAD + level * V_GAP;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Edge drawing — before slots so edges render beneath circles
    // ─────────────────────────────────────────────────────────────────────────

    private void drawEdges(int n) {
        for (int child = 1; child < n; child++) {
            int parent = (child - 1) / 2;
            addEdge(cx[parent], cy[parent], cx[child], cy[child]);
        }
    }

    private void addEdge(double x1, double y1, double x2, double y2) {
        double dx  = x2 - x1;
        double dy  = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len == 0) return;

        double ux = dx / len;
        double uy = dy / len;
        double r  = TreeSlot.RADIUS + 2;

        Line edge = new Line(
            x1 + ux * r, y1 + uy * r,
            x2 - ux * r, y2 - uy * r
        );
        edge.setStroke(EDGE_COLOR);
        edge.setStrokeWidth(EDGE_STROKE_WIDTH);
        edge.setMouseTransparent(true);
        getChildren().add(edge);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Slot construction
    // ─────────────────────────────────────────────────────────────────────────

    private void buildSlots(List<Integer> heapArray) {
        for (int i = 0; i < heapArray.size(); i++) {
            // Pass both the index and the expected value so the slot knows
            // exactly which drag token belongs here.
            TreeSlot slot = new TreeSlot(i, heapArray.get(i));
            slot.setSlotPosition(cx[i], cy[i]);
            treeSlots.add(slot);
            getChildren().add(slot);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drop resolution — used by HeapifyController
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the first unlocked {@link TreeSlot} whose circle contains the
     * given scene-space point, or {@code null} if none match.
     */
    public TreeSlot findSlotAt(double sceneX, double sceneY) {
        for (TreeSlot slot : treeSlots) {
            if (!slot.isLocked() && slot.containsScenePoint(sceneX, sceneY)) {
                return slot;
            }
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Hover feedback — used by HeapifyController during drag
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Highlights unlocked slots containing the scene point; unhighlights all
     * others. Call on every MOUSE_DRAGGED event for live proximity feedback.
     */
    public void highlightNear(double sceneX, double sceneY) {
        for (TreeSlot slot : treeSlots) {
            if (slot.isLocked()) continue;
            if (slot.containsScenePoint(sceneX, sceneY)) {
                slot.highlight();
            } else {
                slot.unhighlight();
            }
        }
    }

    /** Removes highlight from all unlocked slots. Call when any drag ends. */
    public void unhighlightAll() {
        treeSlots.stream()
                 .filter(s -> !s.isLocked())
                 .forEach(TreeSlot::unhighlight);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable view of all slots in heap-index order.
     * HeapifyController uses this to count locked slots for win detection.
     */
    public List<TreeSlot> getTreeSlots() {
        return Collections.unmodifiableList(treeSlots);
    }

    /**
     * Pixel height of this view — used by GameApp for layout.
     */
    public double computedHeight() {
        if (cx.length == 0) return TOP_PAD;
        int deepestLevel = levelOf(cx.length - 1);
        return TOP_PAD + deepestLevel * V_GAP + TreeSlot.RADIUS + 20;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private static int levelOf(int i) {
        return (int) (Math.log(i + 1) / Math.log(2));
    }
}