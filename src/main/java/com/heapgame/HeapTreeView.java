package com.heapgame;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * HeapTreeView — renders a heap as a binary tree using level-order layout.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Compute (x, y) centre positions for every node using a level-order
 *       width-division algorithm — no overlap, symmetric at every level.</li>
 *   <li>Draw connector {@link Line}s from each parent centre to each child
 *       centre <em>before</em> placing {@link DragNode}s so edges always
 *       render beneath the circles.</li>
 *   <li>Instantiate one {@link DragNode} per heap element and call
 *       {@link DragNode#setHomePosition(double, double)} so snap-back works.</li>
 *   <li>Expose {@link #getDragNodes()} so {@code GameController} can attach
 *       {@code onMouseReleased} handlers without reaching into the scene graph.</li>
 *   <li>Support {@link #removeDragNode(DragNode)} — called by the controller
 *       after a correct drop so the node visually "moves" to the array strip.</li>
 * </ul>
 *
 * <p>Layout model:
 * <pre>
 *   Level 0 (root):  1 node  — centred at x = width / 2
 *   Level 1:         2 nodes — evenly split across width
 *   Level d:         2^d nodes — split [0, width] into 2^d equal segments,
 *                                node i sits at segment midpoint
 *   Vertical gap between levels = V_GAP (pixels)
 *   Top padding      = TOP_PAD (pixels from top of this Group)
 * </pre>
 *
 * <p>Usage:
 * <pre>
 *   List&lt;Integer&gt; heapArray = heap.getArray();
 *   HeapTreeView tree = new HeapTreeView(heapArray, 640, 320);
 *   root.getChildren().add(tree);
 *   // then in GameController:
 *   for (DragNode dn : tree.getDragNodes()) {
 *       dn.setOnMouseReleased(e -> controller.handleDrop(dn, e));
 *   }
 * </pre>
 */
public class HeapTreeView extends Group {

    // ── Layout constants ──────────────────────────────────────────────────────

    /** Pixels between node centres on consecutive levels. */
    private static final double V_GAP   = 80.0;

    /** Padding from the top of this Group to the root node centre. */
    private static final double TOP_PAD = 50.0;

    // ── Edge style ────────────────────────────────────────────────────────────

    private static final Color  EDGE_COLOR       = Color.web("#aaaaaa");
    private static final double EDGE_STROKE_WIDTH = 1.5;

    // ── State ─────────────────────────────────────────────────────────────────

    /** Ordered list matching heap-array indices (index 0 = root). */
    private final List<DragNode> dragNodes = new ArrayList<>();

    /** Pre-computed centre positions; index matches heap array. */
    private final double[] cx;
    private final double[] cy;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param heapArray snapshot of the heap's backing array (index 0 = root)
     * @param viewWidth  available pixel width for the tree layout
     */
    public HeapTreeView(List<Integer> heapArray, double viewWidth) {
        int n = heapArray.size();
        cx = new double[n];
        cy = new double[n];

        computePositions(n, viewWidth);
        drawEdges(n);
        buildDragNodes(heapArray);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Layout computation
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Fills {@link #cx} and {@link #cy} for all n nodes.
     *
     * <p>For node at index i:
     * <ul>
     *   <li>Level d = floor(log2(i + 1))</li>
     *   <li>Position within level p = i - (2^d - 1)  (0-based left to right)</li>
     *   <li>Segment width at level d = viewWidth / 2^d</li>
     *   <li>cx[i] = segmentWidth * (p + 0.5)</li>
     *   <li>cy[i] = TOP_PAD + d * V_GAP</li>
     * </ul>
     */
    private void computePositions(int n, double viewWidth) {
        for (int i = 0; i < n; i++) {
            int level = levelOf(i);                      // depth from root
            int nodesAtLevel = 1 << level;               // 2^level
            int posInLevel   = i - (nodesAtLevel - 1);  // 0-based left offset

            double segWidth = viewWidth / nodesAtLevel;
            cx[i] = segWidth * (posInLevel + 0.5);
            cy[i] = TOP_PAD + level * V_GAP;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Edge drawing — must happen before nodes so edges are beneath circles
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Draws a {@link Line} from each parent centre to each child centre.
     * Lines are shortened by {@link DragNode#RADIUS} at both ends so they
     * stop cleanly at the circle boundary rather than poking through.
     */
    private void drawEdges(int n) {
        for (int child = 1; child < n; child++) {
            int parent = (child - 1) / 2;
            addEdge(cx[parent], cy[parent], cx[child], cy[child]);
        }
    }

    /**
     * Creates a {@link Line} between two node centres, inset by
     * {@link DragNode#RADIUS} so the line does not overlap the circles.
     */
    private void addEdge(double x1, double y1, double x2, double y2) {
        double dx  = x2 - x1;
        double dy  = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len == 0) return;

        double ux = dx / len;
        double uy = dy / len;
        double r  = DragNode.RADIUS + 2; // 2 px extra gap

        Line edge = new Line(
            x1 + ux * r, y1 + uy * r,
            x2 - ux * r, y2 - uy * r
        );
        edge.setStroke(EDGE_COLOR);
        edge.setStrokeWidth(EDGE_STROKE_WIDTH);
        // Edges must not receive mouse events — drag pass-through
        edge.setMouseTransparent(true);

        getChildren().add(edge);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DragNode creation
    // ─────────────────────────────────────────────────────────────────────────

    private void buildDragNodes(List<Integer> heapArray) {
        for (int i = 0; i < heapArray.size(); i++) {
            DragNode node = new DragNode(heapArray.get(i), i);
            node.setHomePosition(cx[i], cy[i]);
            dragNodes.add(node);
            getChildren().add(node);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable view of all {@link DragNode}s in heap-array order.
     * GameController iterates this to attach {@code onMouseReleased} handlers.
     */
    public List<DragNode> getDragNodes() {
        return Collections.unmodifiableList(dragNodes);
    }

    /**
     * Removes a {@link DragNode} from the scene graph after a correct drop.
     * The node has already been added to {@code GameHeapView} by the controller;
     * removing it here prevents it from appearing in both places.
     *
     * @param node the node to remove (must be a child of this Group)
     */
    public void removeDragNode(DragNode node) {
        getChildren().remove(node);
        // Keep it in dragNodes list so GameController can still check isLocked()
        // counts — removal from the list is the controller's responsibility.
    }

    /**
     * Returns the pre-computed pixel height of this view, which equals the
     * y-coordinate of the deepest level plus one radius of padding.
     * Useful for GameApp when sizing the scene.
     */
    public double computedHeight() {
        if (cx.length == 0) return TOP_PAD;
        int deepestLevel = levelOf(cx.length - 1);
        return TOP_PAD + deepestLevel * V_GAP + DragNode.RADIUS + 20;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the 0-based depth level for heap index {@code i}.
     * Level 0 = root, Level 1 = children of root, etc.
     * Formula: floor(log2(i + 1))
     */
    private static int levelOf(int i) {
        return (int) (Math.log(i + 1) / Math.log(2));
    }
}