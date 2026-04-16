package com.heapgame;

import java.util.List;

/**
 * Heap&lt;T&gt; — generic interface for a binary heap backed by an array.
 *
 * <p>Both {@link MinHeap} and {@link MaxHeap} implement this interface so that
 * {@link com.heapgame.controller.GameController} can hold either type behind a
 * single reference and call {@link #getArray()} without knowing which ordering
 * rule is in effect.
 *
 * <p>Index arithmetic (shared by all implementations):
 * <pre>
 *   parent(i)      = (i - 1) / 2
 *   leftChild(i)   = 2 * i + 1
 *   rightChild(i)  = 2 * i + 2
 * </pre>
 *
 * @param <T> element type; must be {@link Comparable} so heap-order can be
 *            enforced without an external {@code Comparator}
 */
public interface Heap<T extends Comparable<T>> {

    /**
     * Inserts {@code value} into the heap and restores heap order.
     *
     * @param value the element to add; must not be {@code null}
     */
    void insert(T value);

    /**
     * Returns, but does not remove, the element at the root of the heap.
     *
     * @return the root element
     * @throws java.util.NoSuchElementException if the heap is empty
     */
    T peek();

    /**
     * Removes and returns the root element, then restores heap order.
     *
     * @return the removed root element
     * @throws java.util.NoSuchElementException if the heap is empty
     */
    T extract();

    /**
     * Returns a snapshot of the heap's backing array in heap-index order
     * (index 0 = root, index 1 = left child of root, …).
     *
     * <p>The returned list is a <em>copy</em> — mutations do not affect the
     * heap's internal state.
     *
     * @return immutable-style list of all elements in level-order
     */
    List<T> getArray();

    /**
     * Returns the number of elements currently in the heap.
     *
     * @return element count ≥ 0
     */
    int size();

    /**
     * Returns {@code true} if the heap contains no elements.
     *
     * @return {@code true} when {@link #size()} == 0
     */
    default boolean isEmpty() {
        return size() == 0;
    }
}