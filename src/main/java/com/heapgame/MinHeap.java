package com.heapgame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * MinHeap — array-backed binary min-heap implementing {@link Heap}&lt;T&gt;.
 *
 * <p>Heap property: every parent is <em>less than or equal to</em> both of its
 * children, so {@link #peek()} always returns the smallest element in O(1).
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
 *   insert   O(log n)  — single heapify-up pass
 *   remove   O(log n)  — single heapify-down pass
 *   peek     O(1)
 *   getArray O(n)      — defensive copy
 * </pre>
 *
 * @param <T> element type; must be {@link Comparable}
 */
public class MinHeap<T extends Comparable<T>> implements Heap<T> {

    /** Backing storage; index 0 is always the minimum element. */
    private final List<T> data = new ArrayList<>();

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Appends {@code value} at the end of the backing array and bubbles it
     * upward until the min-heap property is restored.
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
     * Returns the minimum element (root) without removing it.
     *
     * @throws NoSuchElementException if the heap is empty
     */
    @Override
    public T peek() {
        if (isEmpty()) throw new NoSuchElementException("Heap is empty");
        return data.get(0);
    }

    /**
     * Removes and returns the minimum element. Moves the last element to the
     * root and sifts it downward to restore heap order.
     *
     * @throws NoSuchElementException if the heap is empty
     */
    @Override
    public T extract() {
        if (isEmpty()) throw new NoSuchElementException("Heap is empty");
        T min = data.get(0);
        int last = data.size() - 1;
        data.set(0, data.get(last));
        data.remove(last);
        if (!isEmpty()) heapifyDown(0);
        return min;
    }

    /**
     * Returns a defensive copy of the backing array in heap-index order.
     * Index 0 is the minimum; children of index i are at 2i+1 and 2i+2.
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
     * Bubbles the element at {@code index} upward until it is greater than or
     * equal to its parent (min-heap property satisfied upward).
     *
     * @param index starting position (newly inserted tail element)
     */
    private void heapifyUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            // Min-heap: stop if current element >= parent
            if (data.get(index).compareTo(data.get(parent)) >= 0) break;
            swap(index, parent);
            index = parent;
        }
    }

    /**
     * Sifts the element at {@code index} downward, swapping with the smaller
     * child at each step until the min-heap property is restored.
     *
     * @param index starting position (root after a remove)
     */
    private void heapifyDown(int index) {
        int size = data.size();
        while (true) {
            int left     = 2 * index + 1;
            int right    = 2 * index + 2;
            int smallest = index;

            if (left  < size && data.get(left).compareTo(data.get(smallest))  < 0) smallest = left;
            if (right < size && data.get(right).compareTo(data.get(smallest)) < 0) smallest = right;

            if (smallest == index) break; // heap property satisfied
            swap(index, smallest);
            index = smallest;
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
}