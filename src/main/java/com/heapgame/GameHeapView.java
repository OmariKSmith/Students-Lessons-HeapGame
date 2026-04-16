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

/**
 * GameHeapView — the horizontal array strip that the player fills by dragging
 * {@link DragNode}s from {@link HeapTreeView} into the correct positions.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Create one {@link IndexSlot} per heap element and lay them out in a
 *       single horizontal row, evenly spaced inside the given view width.</li>
 *   <li>Draw a thin baseline beneath the slots and an optional "array[ ]"
 *       header label so the student immediately recognises this as an array.</li>
 *   <li>Expose {@link #findSlotAt(double, double)} so GameController can resolve
 *       a drop scene-point to an {@link IndexSlot} in one call.</li>
 *   <li>Expose {@link #highlightNear(double, double)} and
 *       {@link #unhighlightAll()} for live hover feedback while dragging.</li>
 *   <li>Never hold or check any heap values — validation lives in
 *       GameController.</li>
 * </ul>
 *
 * <p>Layout model:
 * <pre>
 *   |←───────────────── viewWidth ─────────────────→|
 *   |  [slot 0]  [slot 1]  [slot 2]  ...  [slot n-1] |
 *        ↑ centre of each slot = slotSpacing * (i + 0.5)
 *   slotSpacing = viewWidth / n
 *   All slots share the same cy (circle centre Y).
 * </pre>
 *
 * <p>Usage:
 * <pre>
 *   GameHeapView arrayView = new GameHeapView(heap.getArray().size(), 640);
 *   root.getChildren().add(arrayView);
 *
 *   // In GameController drag handler:
 *   IndexSlot target = arrayView.findSlotAt(dragNode.getSceneCenterX(),
 *                                           dragNode.getSceneCenterY());
 *   if (target != null && target.getSlotIndex() == dragNode.getHeapIndex()) {
 *       target.markCorrect();
 *       dragNode.markCorrect();
 *   }
 * </pre>
 */
public class GameHeapView extends Group {

    // ── Layout constants ──────────────────────────────────────────────────────

    /** Y coordinate of every slot's circle centre within this Group. */
    private static final double SLOT_CY       = 50.0;

    /** Vertical position of the baseline beneath the slots. */
    private static final double BASELINE_Y    = SLOT_CY + IndexSlot.RADIUS + 6.0;

    /** Minimum horizontal padding so slots don't crowd the edges. */
    private static final double SIDE_PAD      = 20.0;

    // ── Header label ──────────────────────────────────────────────────────────

    private static final double HEADER_Y      = 16.0;
    private static final Color  HEADER_COLOR  = Color.web("#888888");

    // ── Baseline ─────────────────────────────────────────────────────────────

    private static final Color  BASELINE_COLOR       = Color.web("#cccccc");
    private static final double BASELINE_STROKE_WIDTH = 1.0;

    // ── State ─────────────────────────────────────────────────────────────────

    /** Slots in heap-index order (slot 0 = root position). */
    private final List<IndexSlot> slots = new ArrayList<>();

    /** Total pixel width this view was constructed with. */
    private final double viewWidth;

    // ─────────────────────────────────────────────────────────────────────────
    // Constructor
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * @param size      number of elements in the heap (= number of slots)
     * @param viewWidth total pixel width available for the array strip
     */
    public GameHeapView(int size, double viewWidth) {
        this.viewWidth = viewWidth;

        drawHeader(size);
        buildSlots(size);
        drawBaseline();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Build steps (called in constructor order: header → slots → baseline)
    // ─────────────────────────────────────────────────────────────────────────

    /** Draws the "array[ n ]" label at the top-left of this Group. */
    private void drawHeader(int size) {
        Text header = new Text("heap array  [ " + size + " ]");
        header.setFont(Font.font("System", FontWeight.NORMAL, 12));
        header.setFill(HEADER_COLOR);
        header.setX(SIDE_PAD);
        header.setY(HEADER_Y);
        header.setMouseTransparent(true);
        getChildren().add(header);
    }

    /**
     * Creates {@code size} {@link IndexSlot}s and positions them in a
     * single horizontal row within the available width.
     *
     * <p>Spacing: the usable width (minus side padding on both edges) is
     * divided into {@code size} equal segments; each slot is centred on its
     * segment midpoint.
     */
    private void buildSlots(int size) {
        double usable  = viewWidth - 2 * SIDE_PAD;
        double spacing = usable / size;

        for (int i = 0; i < size; i++) {
            double cx = SIDE_PAD + spacing * (i + 0.5);
            IndexSlot slot = new IndexSlot(i);
            slot.setSlotPosition(cx, SLOT_CY);
            slots.add(slot);
            getChildren().add(slot);
        }
    }

    /**
     * Draws a thin horizontal line below all slots to reinforce the visual
     * metaphor of a contiguous array.
     */
    private void drawBaseline() {
        Line base = new Line(SIDE_PAD, BASELINE_Y, viewWidth - SIDE_PAD, BASELINE_Y);
        base.setStroke(BASELINE_COLOR);
        base.setStrokeWidth(BASELINE_STROKE_WIDTH);
        base.setMouseTransparent(true);
        getChildren().add(base);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Drop resolution — used by GameController
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns the first unlocked {@link IndexSlot} whose circle contains the
     * given scene-space point, or {@code null} if no slot matches.
     *
     * <p>GameController calls this on {@code DragNode.onMouseReleased} with
     * {@link DragNode#getSceneCenterX()} and {@link DragNode#getSceneCenterY()}.
     *
     * @param sceneX scene-space X of the dragged node's centre
     * @param sceneY scene-space Y of the dragged node's centre
     * @return matching {@link IndexSlot}, or {@code null}
     */
    public IndexSlot findSlotAt(double sceneX, double sceneY) {
        for (IndexSlot slot : slots) {
            if (!slot.isLocked() && slot.containsScenePoint(sceneX, sceneY)) {
                return slot;
            }
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Hover feedback — used by GameController during drag
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Highlights every unlocked slot that contains the given scene point and
     * unhighlights all others. Call this from {@code DragNode.onMouseDragged}
     * for live proximity feedback.
     *
     * @param sceneX scene-space X of the dragged node's centre
     * @param sceneY scene-space Y of the dragged node's centre
     */
    public void highlightNear(double sceneX, double sceneY) {
        for (IndexSlot slot : slots) {
            if (slot.isLocked()) continue;
            if (slot.containsScenePoint(sceneX, sceneY)) {
                slot.highlight();
            } else {
                slot.unhighlight();
            }
        }
    }

    /**
     * Removes highlight from every unlocked slot. Call this when a drag ends
     * (whether dropped correctly, incorrectly, or cancelled).
     */
    public void unhighlightAll() {
        slots.stream()
             .filter(s -> !s.isLocked())
             .forEach(IndexSlot::unhighlight);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns an unmodifiable view of all slots in heap-index order.
     * Useful for GameController to count locked slots and detect win condition.
     */
    public List<IndexSlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    /**
     * Returns the pixel height of this view from y=0 to the bottom of the
     * lowest element (baseline + label descenders). Useful for GameApp layout.
     */
    public double computedHeight() {
        return BASELINE_Y + IndexSlot.RADIUS + 10.0;
    }
}