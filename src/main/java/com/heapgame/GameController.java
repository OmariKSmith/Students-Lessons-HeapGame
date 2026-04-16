package com.heapgame;

import com.heapgame.Heap;
import com.heapgame.MaxHeap;
import com.heapgame.MinHeap;
import com.heapgame.DragNode;
import com.heapgame.GameHeapView;
import com.heapgame.HeapTreeView;
import com.heapgame.IndexSlot;

import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * GameController — owns the model and both views; wires all interactions.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Generate a random integer set of the requested size and insert every
 *       value into the correct {@link Heap} implementation.</li>
 *   <li>Construct {@link HeapTreeView} and {@link GameHeapView} from the
 *       resulting heap array.</li>
 *   <li>Attach {@code onMouseDragged} and {@code onMouseReleased} handlers to
 *       every {@link DragNode} so drop-validation logic lives in one place.</li>
 *   <li>On release: resolve the drop target via
 *       {@link GameHeapView#findSlotAt}, compare indices, and call the
 *       appropriate visual-state methods on the node and slot.</li>
 *   <li>Detect the win condition (all nodes locked) and invoke the supplied
 *       {@link Runnable} so {@code GameApp} can show a congratulations UI.</li>
 *   <li>Support {@link #reset(int, boolean)} so "New Game" replaces the heap,
 *       both views, and all handlers without recreating the controller.</li>
 * </ul>
 *
 * <p>Design contract:
 * <ul>
 *   <li>This class never touches JavaFX layout or scene structure — it only
 *       calls visual-state methods on view objects it already owns.</li>
 *   <li>The win callback is injected; the controller does not know what
 *       "winning" looks like in the UI.</li>
 *   <li>{@code GameApp} reads {@link #getTreeView()} and
 *       {@link #getArrayView()} to add them to the scene after construction
 *       or after a reset.</li>
 * </ul>
 *
 * <p>Usage:
 * <pre>
 *   GameController ctrl = new GameController(10, true, 640, this::onWin);
 *   treePane.getChildren().setAll(ctrl.getTreeView());
 *   arrayPane.getChildren().setAll(ctrl.getArrayView());
 * </pre>
 */
public class GameController {

    // ── Configuration ─────────────────────────────────────────────────────────

    /** Inclusive lower bound for randomly generated values. */
    private static final int VALUE_MIN = 1;

    /** Inclusive upper bound for randomly generated values. */
    private static final int VALUE_MAX = 99;

    // ── Injected layout config ────────────────────────────────────────────────

    /** Pixel width passed to both views during construction. */
    private final double viewWidth;

    /** Called once when every node has been correctly placed. */
    private final Runnable onWin;

    // ── Live state (replaced on reset) ────────────────────────────────────────

    private Heap<Integer>  heap;
    private HeapTreeView   treeView;
    private GameHeapView   arrayView;

    /** Mutable copy of dragNodes so we can remove entries after correct drops. */
    private List<DragNode> activeDragNodes;

    /** Count of correctly placed nodes; win fires when this reaches heap size. */
    private int lockedCount = 0;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param size      number of elements to generate
     * @param isMinHeap {@code true} for a min-heap, {@code false} for a max-heap
     * @param viewWidth pixel width for both views
     * @param onWin     callback invoked when the player places all nodes correctly
     */
    public GameController(int size, boolean isMinHeap, double viewWidth, Runnable onWin) {
        this.viewWidth = viewWidth;
        this.onWin     = onWin;
        initialise(size, isMinHeap);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Initialisation (shared by constructor and reset)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Builds the heap from a fresh random set, recreates both views, and
     * re-wires all drag handlers. Safe to call multiple times.
     */
    private void initialise(int size, boolean isMinHeap) {
        lockedCount     = 0;
        activeDragNodes = new ArrayList<>();

        // ── 1. Build model ────────────────────────────────────────────────────
        heap = isMinHeap ? new MinHeap() : new MaxHeap();
        List<Integer> values = randomValues(size);
        values.forEach(heap::insert);

        // ── 2. Build views ────────────────────────────────────────────────────
        List<Integer> heapArray = heap.getArray();
        treeView  = new HeapTreeView(heapArray, viewWidth);
        arrayView = new GameHeapView(heapArray.size(), viewWidth);

        // ── 3. Wire drag handlers ─────────────────────────────────────────────
        activeDragNodes.addAll(treeView.getDragNodes());
        activeDragNodes.forEach(this::wireDragHandlers);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public reset entry-point
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Replaces all game state with a fresh round. After this call, callers
     * must swap the old views out of the scene and add the new ones via
     * {@link #getTreeView()} and {@link #getArrayView()}.
     *
     * @param size      number of elements for the new game
     * @param isMinHeap heap type for the new game
     */
    public void reset(int size, boolean isMinHeap) {
        initialise(size, isMinHeap);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drag handler wiring
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Attaches {@code onMouseDragged} (hover feedback) and
     * {@code onMouseReleased} (drop validation) to a single {@link DragNode}.
     *
     * <p>{@code onMousePressed} is handled inside {@link DragNode} itself
     * (records delta, calls {@link DragNode#startDrag()}).
     */
    private void wireDragHandlers(DragNode node) {

        // addEventHandler stacks on top of DragNode's own MOUSE_DRAGGED handler
        // (which does the translate math). setOnMouseDragged would replace it.
        node.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            if (node.isLocked()) return;
            arrayView.highlightNear(node.getSceneCenterX(), node.getSceneCenterY());
            // Do NOT consume — DragNode's handler must also fire.
        });

        node.addEventHandler(MouseEvent.MOUSE_RELEASED, e -> {
            if (node.isLocked()) return;

            arrayView.unhighlightAll();

            IndexSlot target = arrayView.findSlotAt(
                    node.getSceneCenterX(),
                    node.getSceneCenterY());

            if (target != null && target.getSlotIndex() == node.getHeapIndex()) {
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

    /**
     * Called when {@code node} is released over its correct {@link IndexSlot}.
     *
     * <ol>
     *   <li>Lock both the node and the slot (green fill, no further dragging).</li>
     *   <li>Remove the node from the tree view's scene graph.</li>
     *   <li>Remove it from {@code activeDragNodes}.</li>
     *   <li>Increment {@link #lockedCount} and check for win.</li>
     * </ol>
     */
    private void handleCorrectDrop(DragNode node, IndexSlot target) {
        node.markCorrect();
        target.markCorrect();

        treeView.removeDragNode(node);
        activeDragNodes.remove(node);

        lockedCount++;
        if (lockedCount == heap.size()) {
            // Small delay so the last green animation is visible before the
            // win callback fires
            javafx.animation.PauseTransition pause =
                    new javafx.animation.PauseTransition(
                            javafx.util.Duration.millis(400));
            pause.setOnFinished(e -> onWin.run());
            pause.play();
        }
    }

    /**
     * Called when {@code node} is released over the wrong slot or empty space.
     * Triggers the red flash and snap-back animation inside {@link DragNode}.
     */
    private void handleIncorrectDrop(DragNode node) {
        node.flashWrong();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Random value generation
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Generates {@code size} distinct random integers in [{@link #VALUE_MIN},
     * {@link #VALUE_MAX}]. Distinctness prevents duplicate values in the tree,
     * which would make the game ambiguous (two nodes with the same value could
     * both appear to belong in the same slot).
     *
     * @throws IllegalArgumentException if size exceeds the available range
     */
    private List<Integer> randomValues(int size) {
        int range = VALUE_MAX - VALUE_MIN + 1;
        if (size > range) {
            throw new IllegalArgumentException(
                "Requested heap size " + size + " exceeds distinct value range " + range);
        }
        List<Integer> pool = new ArrayList<>(range);
        for (int v = VALUE_MIN; v <= VALUE_MAX; v++) pool.add(v);
        Collections.shuffle(pool, new Random());
        return pool.subList(0, size);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Accessors
    // ─────────────────────────────────────────────────────────────────────────

    /** The tree view — add to the scene after construction or after reset. */
    public HeapTreeView getTreeView()  { return treeView; }

    /** The array view — add to the scene after construction or after reset. */
    public GameHeapView getArrayView() { return arrayView; }

    /** The heap model — exposed for UI labels (e.g. "Min-Heap  |  10 nodes"). */
    public Heap<Integer> getHeap()     { return heap; }

    /**
     * Number of nodes correctly placed so far.
     * Useful for a progress indicator in GameApp.
     */
    public int getLockedCount()        { return lockedCount; }
}
