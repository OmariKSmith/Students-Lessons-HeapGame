package com.heapgame;

import javafx.animation.PauseTransition;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * HeapifyController — owns the model and both Heapify-mode views; wires all
 * drag-and-drop interactions.
 *
 * <p>Inverted logic vs {@link GameController}:
 * <ul>
 *   <li><strong>Source</strong>: {@link ShuffledArrayView} — holds draggable
 *       {@link ArrayDragNode}s in random display order.</li>
 *   <li><strong>Target</strong>: {@link HeapifyTreeView} — holds empty
 *       {@link TreeSlot}s at each tree position.</li>
 *   <li><strong>Validation</strong>: {@code dragNode.getValue() == slot.getExpectedValue()}.</li>
 * </ul>
 *
 * <p>The heap is always built by inserting values in <em>sorted order</em>
 * (ascending for min-heap, descending for max-heap). This produces a single
 * deterministic heap array for any given value set, eliminating the
 * multiple-valid-layouts ambiguity that arises from random insertion order.
 * Every {@link TreeSlot} therefore has exactly one correct answer.
 *
 * Usage:
 * <pre>
 *   HeapifyController ctrl = new HeapifyController(10, true, 640, this::onWin);
 *   arrayPane.getChildren().setAll(ctrl.getArrayView());
 *   treePane.getChildren().setAll(ctrl.getTreeView());
 * </pre>
 */
public class HeapifyController {

    // ── Value range ───────────────────────────────────────────────────────────

    private static final int VALUE_MIN = 1;
    private static final int VALUE_MAX = 99;

    // ── Injected config ───────────────────────────────────────────────────────

    private final double   viewWidth;
    private final Runnable onWin;

    // ── Live state ────────────────────────────────────────────────────────────

    private Heap<Integer>     heap;
    private HeapifyTreeView   treeView;
    private ShuffledArrayView arrayView;

    /** Mutable list of not-yet-placed drag nodes. */
    private List<ArrayDragNode> activeDragNodes;

    /** Incremented on each correct drop; win fires when == heap.size(). */
    private int lockedCount = 0;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param size      number of elements to generate
     * @param isMinHeap {@code true} for min-heap ordering, {@code false} for max
     * @param viewWidth pixel width shared by both views
     * @param onWin     callback fired once all nodes are correctly placed
     */
    public HeapifyController(int size, boolean isMinHeap,
                              double viewWidth, Runnable onWin) {
        this.viewWidth = viewWidth;
        this.onWin     = onWin;
        initialise(size, isMinHeap);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Initialisation
    // ─────────────────────────────────────────────────────────────────────────

    private void initialise(int size, boolean isMinHeap) {
        lockedCount     = 0;
        activeDragNodes = new ArrayList<>();

        // ── 1. Pick random values ─────────────────────────────────────────────
        List<Integer> values = randomValues(size);

        // ── 2. Sort before inserting ──────────────────────────────────────────
        // Ascending for min-heap → the heap array is always the sorted sequence.
        // Descending for max-heap → the heap array is always the reverse-sorted
        // sequence. Either way, the result is deterministic for any value set,
        // so every TreeSlot has exactly one correct answer.
        Collections.sort(values);
        if (!isMinHeap) Collections.reverse(values);

        // ── 3. Build heap model ───────────────────────────────────────────────
        heap = isMinHeap ? new MinHeap<>() : new MaxHeap<>();
        values.forEach(heap::insert);

        List<Integer> heapArray = heap.getArray();

        // ── 4. Build views ────────────────────────────────────────────────────
        // Tree holds empty slots at correct positions (the targets).
        treeView  = new HeapifyTreeView(heapArray, viewWidth);
        // Array holds the same values shuffled (the drag sources).
        arrayView = new ShuffledArrayView(heapArray, viewWidth);

        // ── 5. Wire drag handlers ─────────────────────────────────────────────
        activeDragNodes.addAll(arrayView.getDragNodes());
        activeDragNodes.forEach(this::wireDragHandlers);

        System.out.println("═══════════════════════════════════");
        System.out.println("         MAX-HEAP DEMO             ");
        System.out.println("═══════════════════════════════════");

        MaxHeap<Integer> maxHeap = new MaxHeap<>();

//        // Insert elements
        int[] values2 = {12, 39, 20, 45, 50};
        System.out.print("Inserting: ");
        for (int v : heap.getArray()) {
            System.out.print(v + " ");
            maxHeap.insert(v);
        }
        System.out.println("\n" + maxHeap);
        System.out.println("Peek (max): " + maxHeap.peek());
        System.out.println("Size: " + maxHeap.size());

        System.out.println("\n--- Extracting all ---");
        while (!maxHeap.isEmpty()) {
            System.out.print(maxHeap.extract() + " ");
        }
        System.out.println("← descending order\n");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Reset
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Replaces all state with a fresh round. Callers must swap views in the
     * scene via {@link #getTreeView()} and {@link #getArrayView()} afterwards.
     */
    public void reset(int size, boolean isMinHeap) {
        initialise(size, isMinHeap);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drag handler wiring
    // ─────────────────────────────────────────────────────────────────────────

    private void wireDragHandlers(ArrayDragNode node) {

        // Live hover feedback — stacks on ArrayDragNode's own translate handler
        // because we use addEventHandler, not setOnMouseDragged.
        node.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            if (node.isLocked()) return;
            treeView.highlightNear(node.getSceneCenterX(), node.getSceneCenterY());
            // Do NOT consume — ArrayDragNode's translate handler must also fire.
        });

        // Drop validation
        node.addEventHandler(MouseEvent.MOUSE_RELEASED, e -> {
            if (node.isLocked()) return;

            treeView.unhighlightAll();

            TreeSlot target = treeView.findSlotAt(
                    node.getSceneCenterX(),
                    node.getSceneCenterY());

            if (target != null && target.getExpectedValue() == node.getValue()) {
                handleCorrectDrop(node, target);
            } else {
                handleIncorrectDrop(node);
            }

            e.consume();
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drop outcomes
    // ─────────────────────────────────────────────────────────────────────────

    private void handleCorrectDrop(ArrayDragNode node, TreeSlot target) {
        node.markCorrect();
        target.markCorrect(node.getValue());

        activeDragNodes.remove(node);
        lockedCount++;

        if (lockedCount == heap.size()) {
            PauseTransition pause = new PauseTransition(Duration.millis(400));
            pause.setOnFinished(e -> onWin.run());
            pause.play();
        }
    }

    private void handleIncorrectDrop(ArrayDragNode node) {
        node.flashWrong();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Value generation
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns {@code size} distinct random integers in [{@link #VALUE_MIN},
     * {@link #VALUE_MAX}] in a randomly shuffled order.
     */
    private List<Integer> randomValues(int size) {
        int range = VALUE_MAX - VALUE_MIN + 1;
        if (size > range) throw new IllegalArgumentException(
            "Requested size " + size + " exceeds distinct value range " + range);
        List<Integer> pool = new ArrayList<>(range);
        for (int v = VALUE_MIN; v <= VALUE_MAX; v++) pool.add(v);
        Collections.shuffle(pool, new Random());
        return new ArrayList<>(pool.subList(0, size));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Accessors
    // ─────────────────────────────────────────────────────────────────────────

    /** The tree view (drop targets) — add to the scene after construction or reset. */
    public HeapifyTreeView   getTreeView()    { return treeView; }

    /** The array view (drag sources) — add to the scene after construction or reset. */
    public ShuffledArrayView getArrayView()   { return arrayView; }

    /** The underlying heap model. */
    public Heap<Integer>     getHeap()        { return heap; }

    /** Number of correctly placed nodes so far. */
    public int               getLockedCount() { return lockedCount; }


}