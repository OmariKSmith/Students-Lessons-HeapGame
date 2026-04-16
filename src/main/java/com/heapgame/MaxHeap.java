package com.heapgame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * MaxHeap — array-backed binary max-heap implementing {@link Heap}&lt;T&gt;.
 *
 * <p>Heap property: every parent is <em>greater than or equal to</em> both of
 * its children, so {@link #peek()} always returns the largest element in O(1).
 *
 * <p>The implementation mirrors {@link MinHeap} exactly; the only difference is
 * the comparison direction in {@link #heapifyUp} and {@link #heapifyDown} —
 * {@code >} becomes {@code <} (stop when current ≤ parent) and "smallest"
 * becomes "largest".
 *
 * <p>Index arithmetic (0-based):
 * <pre>
 *   parent(i)    = (i - 1) / 2
 *   left(i)      = 2 * i + 1
 *   right(i)     = 2 * i + 2
 * </pre>
 *
 * <p>Complexity:
 * <pre>
 *   insert   O(log n)
 *   remove   O(log n)
 *   peek     O(1)
 *   getArray O(n)
 * </pre>
 *
 * @param <T> element type; must be {@link Comparable}
 */
public class MaxHeap<T extends Comparable<T>> implements Heap<T> {

    /** Backing storage; index 0 is always the maximum element. */
    private final List<T> data = new ArrayList<>();

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Appends {@code value} at the end of the backing array and bubbles it
     * upward until the max-heap property is restored.
     *
     * @param value must not be {@code null}
     */
    @Override
    public void insert(T value) {
        if (value == null) throw new IllegalArgumentException("null values are not permitted");
        data.add(value);
        heapifyUp(data.size() - 1);
    }

    /**
     * Returns the maximum element (root) without removing it.
     *
     * @throws NoSuchElementException if the heap is empty
     */
    @Override
    public T peek() {
        if (isEmpty()) throw new NoSuchElementException("Heap is empty");
        return data.get(0);
    }

    /**
     * Removes and returns the maximum element. Moves the last element to the
     * root and sifts it downward to restore heap order.
     *
     * @throws NoSuchElementException if the heap is empty
     */
    @Override
    public T extract() {
        if (isEmpty()) throw new NoSuchElementException("Heap is empty");
        T max = data.get(0);
        int last = data.size() - 1;
        data.set(0, data.get(last));
        data.remove(last);
        if (!isEmpty()) heapifyDown(0);
        return max;
    }

    /**
     * Returns a defensive copy of the backing array in heap-index order.
     * Index 0 is the maximum; children of index i are at 2i+1 and 2i+2.
     */
    @Override
    public List<T> getArray() {
        return Collections.unmodifiableList(new ArrayList<>(data));
    }

    @Override
    public int size() {
        return data.size();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Heapify helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Bubbles the element at {@code index} upward until it is less than or
     * equal to its parent (max-heap property satisfied upward).
     *
     * @param index starting position (newly inserted tail element)
     */
    private void heapifyUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            // Max-heap: stop if current element <= parent
            if (data.get(index).compareTo(data.get(parent)) <= 0) break;
            swap(index, parent);
            index = parent;
        }
    }

    /**
     * Sifts the element at {@code index} downward, swapping with the larger
     * child at each step until the max-heap property is restored.
     *
     * @param index starting position (root after a remove)
     */
    private void heapifyDown(int index) {
        int size = data.size();
        while (true) {
            int left    = 2 * index + 1;
            int right   = 2 * index + 2;
            int largest = index;

            if (left  < size && data.get(left).compareTo(data.get(largest))  > 0) largest = left;
            if (right < size && data.get(right).compareTo(data.get(largest)) > 0) largest = right;

            if (largest == index) break; // heap property satisfied
            swap(index, largest);
            index = largest;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utility
    // ─────────────────────────────────────────────────────────────────────────

    private void swap(int i, int j) {
        T tmp = data.get(i);
        data.set(i, data.get(j));
        data.set(j, tmp);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("MaxHeap[");
        for (int i = 0; i < data.size(); i++) {
            sb.append(data.get(i));
            if (i < data.size() - 1) sb.append(", ");
        }
        sb.append("]");
        return sb.toString();
    }
}