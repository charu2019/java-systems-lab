package com.javasystemslab.algorithms.advanced;

import java.util.*;
import java.util.function.BinaryOperator;

/**
 * Generic Segment Tree for range queries and point updates.
 * Supports sum, min, max, and custom associative operations.
 * Build: O(n), Query: O(log n), Update: O(log n).
 *
 * @param <T> the type of elements in the segment tree
 */
public class SegmentTree<T> {

    private final T[] tree;
    private final int n;
    private final BinaryOperator<T> mergeFunction;
    private final T identityElement;

    /**
     * Constructs a segment tree from an array.
     *
     * @param data           input array
     * @param mergeFunction  associative operation (e.g., Integer::sum, Integer::min)
     * @param identity       identity element for the operation (0 for sum, Integer.MAX_VALUE for min)
     */
    @SuppressWarnings("unchecked")
    public SegmentTree(T[] data, BinaryOperator<T> mergeFunction, T identity) {
        this.n = data.length;
        this.mergeFunction = mergeFunction;
        this.identityElement = identity;
        this.tree = (T[]) new Object[4 * n];
        build(data, 1, 0, n - 1);
    }

    private void build(T[] data, int node, int start, int end) {
        if (start == end) {
            tree[node] = data[start];
        } else {
            int mid = (start + end) / 2;
            build(data, 2 * node, start, mid);
            build(data, 2 * node + 1, mid + 1, end);
            tree[node] = mergeFunction.apply(tree[2 * node], tree[2 * node + 1]);
        }
    }

    /**
     * Queries the range [left, right] (inclusive).
     *
     * @param left  left boundary (0-indexed)
     * @param right right boundary (0-indexed)
     * @return the result of the merge operation over the range
     */
    public T query(int left, int right) {
        return query(1, 0, n - 1, left, right);
    }

    private T query(int node, int start, int end, int left, int right) {
        if (right < start || end < left) {
            return identityElement;
        }
        if (left <= start && end <= right) {
            return tree[node];
        }
        int mid = (start + end) / 2;
        T leftResult = query(2 * node, start, mid, left, right);
        T rightResult = query(2 * node + 1, mid + 1, end, left, right);
        return mergeFunction.apply(leftResult, rightResult);
    }

    /**
     * Updates the element at index idx to the given value.
     *
     * @param idx   index to update (0-indexed)
     * @param value new value
     */
    public void update(int idx, T value) {
        update(1, 0, n - 1, idx, value);
    }

    private void update(int node, int start, int end, int idx, T value) {
        if (start == end) {
            tree[node] = value;
        } else {
            int mid = (start + end) / 2;
            if (idx <= mid) {
                update(2 * node, start, mid, idx, value);
            } else {
                update(2 * node + 1, mid + 1, end, idx, value);
            }
            tree[node] = mergeFunction.apply(tree[2 * node], tree[2 * node + 1]);
        }
    }

    /**
     * Returns the size of the original array.
     */
    public int size() {
        return n;
    }

    // ===== Convenience factory methods =====

    /**
     * Creates a sum segment tree.
     */
    public static SegmentTree<Integer> sumTree(Integer[] data) {
        return new SegmentTree<>(data, Integer::sum, 0);
    }

    /**
     * Creates a min segment tree.
     */
    public static SegmentTree<Integer> minTree(Integer[] data) {
        return new SegmentTree<>(data, Integer::min, Integer.MAX_VALUE);
    }

    /**
     * Creates a max segment tree.
     */
    public static SegmentTree<Integer> maxTree(Integer[] data) {
        return new SegmentTree<>(data, Integer::max, Integer.MIN_VALUE);
    }

    /**
     * Creates a product segment tree.
     */
    public static SegmentTree<Long> productTree(Long[] data) {
        return new SegmentTree<>(data, (a, b) -> a * b, 1L);
    }

    public static void main(String[] args) {
        System.out.println("=== Segment Tree Demo ===\n");

        Integer[] data = {1, 3, 5, 7, 9, 11};
        System.out.println("Array: " + Arrays.toString(data));

        // Sum Segment Tree
        SegmentTree<Integer> sumTree = SegmentTree.sumTree(data);
        System.out.println("\n--- Sum Segment Tree ---");
        System.out.println("Sum [0, 5]: " + sumTree.query(0, 5));
        System.out.println("Sum [1, 3]: " + sumTree.query(1, 3));
        System.out.println("Sum [2, 4]: " + sumTree.query(2, 4));

        sumTree.update(2, 10);
        System.out.println("After update index 2 to 10:");
        System.out.println("Sum [0, 5]: " + sumTree.query(0, 5));
        System.out.println("Sum [1, 3]: " + sumTree.query(1, 3));

        // Min Segment Tree
        SegmentTree<Integer> minTree = SegmentTree.minTree(data);
        System.out.println("\n--- Min Segment Tree ---");
        System.out.println("Min [0, 5]: " + minTree.query(0, 5));
        System.out.println("Min [1, 3]: " + minTree.query(1, 3));

        // Max Segment Tree
        SegmentTree<Integer> maxTree = SegmentTree.maxTree(data);
        System.out.println("\n--- Max Segment Tree ---");
        System.out.println("Max [0, 5]: " + maxTree.query(0, 5));
        System.out.println("Max [1, 3]: " + maxTree.query(1, 3));

        // Product Segment Tree
        Long[] longData = {2L, 3L, 4L, 5L, 6L};
        SegmentTree<Long> prodTree = SegmentTree.productTree(longData);
        System.out.println("\n--- Product Segment Tree ---");
        System.out.println("Array: " + Arrays.toString(longData));
        System.out.println("Product [0, 4]: " + prodTree.query(0, 4));
        System.out.println("Product [1, 3]: " + prodTree.query(1, 3));
    }
}
