package com.javasystemslab.algorithms.advanced;

import java.util.Arrays;

/**
 * Binary Indexed Tree (Fenwick Tree) for efficient prefix sum queries and point updates.
 * Supports point update and prefix sum query in O(log n) time.
 * Space efficient: O(n) using a single array.
 * Also includes range update optimization using difference array technique.
 */
public class FenwickTree {

    private final long[] tree;
    private final int n;

    /**
     * Constructs a Fenwick Tree from an initial array.
     *
     * @param data initial array (1-indexed internally)
     */
    public FenwickTree(long[] data) {
        this.n = data.length;
        this.tree = new long[n + 1];
        for (int i = 0; i < n; i++) {
            update(i, data[i]);
        }
    }

    /**
     * Constructs an empty Fenwick Tree of given size.
     */
    public FenwickTree(int size) {
        this.n = size;
        this.tree = new long[n + 1];
    }

    /**
     * Updates element at index idx by adding delta (0-indexed).
     *
     * @param idx   index to update (0-indexed)
     * @param delta value to add
     */
    public void update(int idx, long delta) {
        idx++; // Convert to 1-indexed
        while (idx <= n) {
            tree[idx] += delta;
            idx += idx & (-idx); // lowest set bit
        }
    }

    /**
     * Sets the value at index idx (0-indexed).
     * Computes delta from current prefix sum difference.
     *
     * @param idx   index to set
     * @param value new value
     */
    public void setValue(int idx, long value) {
        long current = rangeQuery(idx, idx);
        update(idx, value - current);
    }

    /**
     * Returns prefix sum from index 0 to idx (inclusive, 0-indexed).
     *
     * @param idx end index (0-indexed)
     * @return prefix sum
     */
    public long query(int idx) {
        long sum = 0;
        idx++; // Convert to 1-indexed
        while (idx > 0) {
            sum += tree[idx];
            idx -= idx & (-idx); // remove lowest set bit
        }
        return sum;
    }

    /**
     * Returns range sum from left to right (inclusive, 0-indexed).
     *
     * @param left  start index (0-indexed)
     * @param right end index (0-indexed)
     * @return sum of elements in range
     */
    public long rangeQuery(int left, int right) {
        if (left == 0) return query(right);
        return query(right) - query(left - 1);
    }

    /**
     * Returns the size of the tree.
     */
    public int size() {
        return n;
    }

    /**
     * Finds the smallest index with prefix sum >= target (0-indexed).
     * Uses binary lifting for O(log n) search.
     *
     * @param target the target prefix sum
     * @return smallest index i such that sum(0..i) >= target, or -1 if not found
     */
    public int lowerBound(long target) {
        int idx = 0;
        int bitMask = Integer.highestOneBit(n);
        long sum = 0;

        while (bitMask > 0) {
            int nextIdx = idx + bitMask;
            if (nextIdx <= n && sum + tree[nextIdx] < target) {
                sum += tree[nextIdx];
                idx = nextIdx;
            }
            bitMask >>= 1;
        }

        return idx < n ? idx : -1;
    }

    // ===== Range Update Fenwick Tree =====

    /**
     * Range update Fenwick Tree using difference array technique.
     * Supports adding a value to all elements in range [left, right].
     * Point query returns the value at a specific index.
     */
    public static class RangeUpdateFenwickTree {
        private final FenwickTree bit1;
        private final FenwickTree bit2;
        private final int n;

        public RangeUpdateFenwickTree(int size) {
            this.n = size;
            this.bit1 = new FenwickTree(size);
            this.bit2 = new FenwickTree(size);
        }

        /**
         * Adds delta to all elements in range [left, right] (0-indexed).
         */
        public void rangeUpdate(int left, int right, long delta) {
            bit1.update(left, delta);
            bit1.update(right + 1, -delta);
            bit2.update(left, delta * (left - 1));
            bit2.update(right + 1, -delta * right);
        }

        /**
         * Returns the value at index idx (0-indexed).
         */
        public long pointQuery(int idx) {
            return bit1.query(idx) * idx - bit2.query(idx);
        }

        /**
         * Returns range sum from left to right (0-indexed).
         */
        public long rangeSum(int left, int right) {
            return pointQuery(right) - (left > 0 ? pointQuery(left - 1) : 0);
        }
    }

    public static void main(String[] args) {
        System.out.println("=== Fenwick Tree Demo ===\n");

        // Basic Fenwick Tree
        long[] data = {1, 3, 5, 7, 9, 11};
        FenwickTree ft = new FenwickTree(data);
        System.out.println("Array: " + Arrays.toString(data));
        System.out.println("\nPrefix sum queries:");
        System.out.println("  sum(0..2) = " + ft.rangeQuery(0, 2));
        System.out.println("  sum(0..5) = " + ft.rangeQuery(0, 5));
        System.out.println("  sum(1..3) = " + ft.rangeQuery(1, 3));

        System.out.println("\nAfter update index 2 by +5:");
        ft.update(2, 5);
        System.out.println("  sum(0..5) = " + ft.rangeQuery(0, 5));
        System.out.println("  sum(1..3) = " + ft.rangeQuery(1, 3));

        // Range Update Fenwick Tree
        System.out.println("\n--- Range Update Fenwick Tree ---");
        RangeUpdateFenwickTree ruft = new RangeUpdateFenwickTree(6);
        System.out.println("Initial array: [0, 0, 0, 0, 0, 0]");

        ruft.rangeUpdate(0, 3, 5);
        System.out.println("After rangeUpdate(0, 3, 5):");
        System.out.println("  Point values: " +
            ruft.pointQuery(0) + ", " + ruft.pointQuery(1) + ", " +
            ruft.pointQuery(2) + ", " + ruft.pointQuery(3) + ", " +
            ruft.pointQuery(4) + ", " + ruft.pointQuery(5));

        ruft.rangeUpdate(2, 5, 3);
        System.out.println("After rangeUpdate(2, 5, 3):");
        System.out.println("  Point values: " +
            ruft.pointQuery(0) + ", " + ruft.pointQuery(1) + ", " +
            ruft.pointQuery(2) + ", " + ruft.pointQuery(3) + ", " +
            ruft.pointQuery(4) + ", " + ruft.pointQuery(5));

        System.out.println("  Range sum(0, 5) = " + ruft.rangeSum(0, 5));
        System.out.println("  Range sum(2, 4) = " + ruft.rangeSum(2, 4));
    }
}
