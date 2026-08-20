package com.javasystemslab.algorithms.dp;

import java.util.*;

/**
 * 0/1 Knapsack problem using dynamic programming.
 * Given items with weights and values, maximize total value within weight capacity.
 * Provides recursive memoized, bottom-up tabulation, and item reconstruction.
 */
public class Knapsack {

    /**
     * Recursive memoized approach for 0/1 Knapsack.
     *
     * @param weights   array of item weights
     * @param values    array of item values
     * @param capacity  maximum weight capacity
     * @return maximum achievable value
     */
    public static int knapsackMemoized(int[] weights, int[] values, int capacity) {
        int n = weights.length;
        int[][] memo = new int[n + 1][capacity + 1];
        for (int[] row : memo) Arrays.fill(row, -1);
        return knapsackRec(weights, values, n, capacity, memo);
    }

    private static int knapsackRec(int[] weights, int[] values, int n, int capacity, int[][] memo) {
        if (n == 0 || capacity == 0) return 0;
        if (memo[n][capacity] != -1) return memo[n][capacity];

        if (weights[n - 1] > capacity) {
            memo[n][capacity] = knapsackRec(weights, values, n - 1, capacity, memo);
        } else {
            int include = values[n - 1] + knapsackRec(weights, values, n - 1, capacity - weights[n - 1], memo);
            int exclude = knapsackRec(weights, values, n - 1, capacity, memo);
            memo[n][capacity] = Math.max(include, exclude);
        }
        return memo[n][capacity];
    }

    /**
     * Bottom-up tabulation approach for 0/1 Knapsack.
     *
     * @param weights   array of item weights
     * @param values    array of item values
     * @param capacity  maximum weight capacity
     * @return maximum achievable value
     */
    public static int knapsackTabulation(int[] weights, int[] values, int capacity) {
        int n = weights.length;
        int[][] dp = new int[n + 1][capacity + 1];

        for (int i = 1; i <= n; i++) {
            for (int w = 0; w <= capacity; w++) {
                dp[i][w] = dp[i - 1][w]; // exclude item i
                if (weights[i - 1] <= w) {
                    dp[i][w] = Math.max(dp[i][w], dp[i - 1][w - weights[i - 1]] + values[i - 1]);
                }
            }
        }
        return dp[n][capacity];
    }

    /**
     * Space-optimized bottom-up approach using 1D array.
     */
    public static int knapsackOptimized(int[] weights, int[] values, int capacity) {
        int[] dp = new int[capacity + 1];

        for (int i = 0; i < weights.length; i++) {
            // Traverse backwards to avoid using the same item twice
            for (int w = capacity; w >= weights[i]; w--) {
                dp[w] = Math.max(dp[w], dp[w - weights[i]] + values[i]);
            }
        }
        return dp[capacity];
    }

    /**
     * Reconstructs the items selected in the optimal solution.
     *
     * @param weights   array of item weights
     * @param values    array of item values
     * @param capacity  maximum weight capacity
     * @return list of selected item indices (0-based)
     */
    public static List<Integer> reconstructItems(int[] weights, int[] values, int capacity) {
        int n = weights.length;
        int[][] dp = new int[n + 1][capacity + 1];

        for (int i = 1; i <= n; i++) {
            for (int w = 0; w <= capacity; w++) {
                dp[i][w] = dp[i - 1][w];
                if (weights[i - 1] <= w) {
                    dp[i][w] = Math.max(dp[i][w], dp[i - 1][w - weights[i - 1]] + values[i - 1]);
                }
            }
        }

        List<Integer> selected = new ArrayList<>();
        int w = capacity;
        for (int i = n; i > 0; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                selected.add(i - 1);
                w -= weights[i - 1];
            }
        }
        Collections.reverse(selected);
        return selected;
    }

    /**
     * Unbounded Knapsack - items can be used multiple times.
     */
    public static int unboundedKnapsack(int[] weights, int[] values, int capacity) {
        int[] dp = new int[capacity + 1];

        for (int w = 1; w <= capacity; w++) {
            for (int i = 0; i < weights.length; i++) {
                if (weights[i] <= w) {
                    dp[w] = Math.max(dp[w], dp[w - weights[i]] + values[i]);
                }
            }
        }
        return dp[capacity];
    }

    public static void main(String[] args) {
        System.out.println("=== 0/1 Knapsack Demo ===\n");

        int[] weights = {2, 3, 4, 5};
        int[] values = {3, 4, 5, 6};
        int capacity = 8;

        System.out.println("Items (weight, value):");
        for (int i = 0; i < weights.length; i++) {
            System.out.println("  Item " + i + ": weight=" + weights[i] + ", value=" + values[i]);
        }
        System.out.println("Capacity: " + capacity);

        System.out.println("\nMax value (memoized):    " + knapsackMemoized(weights, values, capacity));
        System.out.println("Max value (tabulation):  " + knapsackTabulation(weights, values, capacity));
        System.out.println("Max value (optimized):   " + knapsackOptimized(weights, values, capacity));

        List<Integer> items = reconstructItems(weights, values, capacity);
        System.out.println("\nSelected items: " + items);
        int totalWeight = 0, totalValue = 0;
        for (int idx : items) {
            totalWeight += weights[idx];
            totalValue += values[idx];
            System.out.println("  Item " + idx + ": weight=" + weights[idx] + ", value=" + values[idx]);
        }
        System.out.println("Total weight: " + totalWeight + ", Total value: " + totalValue);

        System.out.println("\n--- Unbounded Knapsack ---");
        System.out.println("Max value (unbounded): " + unboundedKnapsack(weights, values, capacity));
    }
}
