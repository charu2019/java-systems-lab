package com.javasystemslab.algorithms.dp;

import java.util.*;

/**
 * Matrix Chain Multiplication using dynamic programming.
 * Finds the optimal parenthesization to minimize the total number of scalar multiplications.
 * Given a chain of matrices A1, A2, ..., An, determine the most efficient way to multiply them.
 */
public class MatrixChain {

    /**
     * Computes the minimum number of scalar multiplications needed.
     *
     * @param dimensions array of dimensions where matrix i has dimensions[i-1] x dimensions[i]
     *                   For matrices A1(p x q), A2(q x r), A3(r x s), dimensions = {p, q, r, s}
     * @return minimum number of multiplications
     */
    public static int matrixChainOrder(int[] dimensions) {
        int n = dimensions.length - 1; // number of matrices
        int[][] dp = new int[n + 1][n + 1];

        // dp[i][j] = min multiplications for multiplying matrices i through j
        // dp[i][i] = 0 (single matrix needs no multiplication)

        for (int len = 2; len <= n; len++) { // chain length
            for (int i = 1; i <= n - len + 1; i++) {
                int j = i + len - 1;
                dp[i][j] = Integer.MAX_VALUE;

                for (int k = i; k < j; k++) {
                    int cost = dp[i][k] + dp[k + 1][j]
                             + dimensions[i - 1] * dimensions[k] * dimensions[j];
                    if (cost < dp[i][j]) {
                        dp[i][j] = cost;
                    }
                }
            }
        }
        return dp[1][n];
    }

    /**
     * Returns the optimal parenthesization as a string.
     *
     * @param dimensions array of matrix dimensions
     * @return string representing optimal parenthesization
     */
    public static String optimalParenthesization(int[] dimensions) {
        int n = dimensions.length - 1;
        int[][] dp = new int[n + 1][n + 1];
        int[][] split = new int[n + 1][n + 1];

        for (int len = 2; len <= n; len++) {
            for (int i = 1; i <= n - len + 1; i++) {
                int j = i + len - 1;
                dp[i][j] = Integer.MAX_VALUE;

                for (int k = i; k < j; k++) {
                    int cost = dp[i][k] + dp[k + 1][j]
                             + dimensions[i - 1] * dimensions[k] * dimensions[j];
                    if (cost < dp[i][j]) {
                        dp[i][j] = cost;
                        split[i][j] = k;
                    }
                }
            }
        }

        return buildParenthesization(split, 1, n);
    }

    private static String buildParenthesization(int[][] split, int i, int j) {
        if (i == j) {
            return "A" + i;
        }
        int k = split[i][j];
        return "(" + buildParenthesization(split, i, k) + " x "
                   + buildParenthesization(split, k + 1, j) + ")";
    }

    /**
     * Returns the full DP table for visualization.
     */
    public static int[][] getDPTable(int[] dimensions) {
        int n = dimensions.length - 1;
        int[][] dp = new int[n + 1][n + 1];

        for (int len = 2; len <= n; len++) {
            for (int i = 1; i <= n - len + 1; i++) {
                int j = i + len - 1;
                dp[i][j] = Integer.MAX_VALUE;
                for (int k = i; k < j; k++) {
                    int cost = dp[i][k] + dp[k + 1][j]
                             + dimensions[i - 1] * dimensions[k] * dimensions[j];
                    dp[i][j] = Math.min(dp[i][j], cost);
                }
            }
        }
        return dp;
    }

    public static void main(String[] args) {
        System.out.println("=== Matrix Chain Multiplication Demo ===\n");

        // Example 1: 6 matrices
        // A1: 30x35, A2: 35x15, A3: 15x5, A4: 5x10, A5: 10x20, A6: 20x25
        int[] dims1 = {30, 35, 15, 5, 10, 20, 25};
        System.out.println("Matrix dimensions: " + Arrays.toString(dims1));
        System.out.println("A1: 30x35, A2: 35x15, A3: 15x5, A4: 5x10, A5: 10x20, A6: 20x25");
        System.out.println("Min multiplications: " + matrixChainOrder(dims1));
        System.out.println("Optimal parenthesization: " + optimalParenthesization(dims1));

        // Example 2: 4 matrices
        int[] dims2 = {10, 30, 5, 60};
        System.out.println("\nMatrix dimensions: " + Arrays.toString(dims2));
        System.out.println("A1: 10x30, A2: 30x5, A3: 5x60");
        System.out.println("Min multiplications: " + matrixChainOrder(dims2));
        System.out.println("Optimal parenthesization: " + optimalParenthesization(dims2));

        // Print DP table
        System.out.println("\nDP Table for Example 1:");
        int[][] table = getDPTable(dims1);
        System.out.print("     ");
        for (int j = 1; j <= 6; j++) System.out.printf("%8d", j);
        System.out.println();
        for (int i = 1; i <= 6; i++) {
            System.out.print("  " + i + "  ");
            for (int j = 1; j <= 6; j++) {
                if (j < i) {
                    System.out.print("       -");
                } else {
                    System.out.printf("%8d", table[i][j]);
                }
            }
            System.out.println();
        }
    }
}
