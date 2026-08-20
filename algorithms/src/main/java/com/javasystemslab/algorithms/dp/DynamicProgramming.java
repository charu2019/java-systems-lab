package com.javasystemslab.algorithms.dp;

import java.util.*;

/**
 * Classic Dynamic Programming problems with both recursive (memoized) and
 * bottom-up tabulation approaches. Each method demonstrates a different DP paradigm.
 */
public class DynamicProgramming {

    // ===== Fibonacci =====

    /**
     * Fibonacci with top-down memoization.
     *
     * @param n the index in the Fibonacci sequence
     * @return the nth Fibonacci number
     */
    public static long fibonacciMemoized(int n) {
        if (n <= 0) return 0;
        if (n == 1) return 1;
        long[] memo = new long[n + 1];
        Arrays.fill(memo, -1);
        return fibMemo(n, memo);
    }

    private static long fibMemo(int n, long[] memo) {
        if (n <= 1) return n;
        if (memo[n] != -1) return memo[n];
        memo[n] = fibMemo(n - 1, memo) + fibMemo(n - 2, memo);
        return memo[n];
    }

    /**
     * Fibonacci with bottom-up tabulation.
     *
     * @param n the index in the Fibonacci sequence
     * @return the nth Fibonacci number
     */
    public static long fibonacciTabulation(int n) {
        if (n <= 0) return 0;
        if (n == 1) return 1;

        long[] dp = new long[n + 1];
        dp[0] = 0;
        dp[1] = 1;
        for (int i = 2; i <= n; i++) {
            dp[i] = dp[i - 1] + dp[i - 2];
        }
        return dp[n];
    }

    /**
     * Fibonacci with O(1) space optimization.
     */
    public static long fibonacciOptimized(int n) {
        if (n <= 0) return 0;
        if (n == 1) return 1;
        long prev2 = 0, prev1 = 1, current = 0;
        for (int i = 2; i <= n; i++) {
            current = prev1 + prev2;
            prev2 = prev1;
            prev1 = current;
        }
        return current;
    }

    // ===== Coin Change =====

    /**
     * Minimum number of coins to make a given amount.
     *
     * @param coins  available coin denominations
     * @param amount target amount
     * @return minimum number of coins, or -1 if impossible
     */
    public static int coinChange(int[] coins, int amount) {
        int[] dp = new int[amount + 1];
        Arrays.fill(dp, amount + 1);
        dp[0] = 0;

        for (int i = 1; i <= amount; i++) {
            for (int coin : coins) {
                if (coin <= i && dp[i - coin] + 1 < dp[i]) {
                    dp[i] = dp[i - coin] + 1;
                }
            }
        }
        return dp[amount] > amount ? -1 : dp[amount];
    }

    /**
     * Number of ways to make a given amount using given coins.
     */
    public static int coinChangeWays(int[] coins, int amount) {
        int[] dp = new int[amount + 1];
        dp[0] = 1;

        for (int coin : coins) {
            for (int i = coin; i <= amount; i++) {
                dp[i] += dp[i - coin];
            }
        }
        return dp[amount];
    }

    /**
     * Returns the actual coins used in the minimum coin change.
     */
    public static List<Integer> coinChangePath(int[] coins, int amount) {
        int[] dp = new int[amount + 1];
        int[] parent = new int[amount + 1];
        Arrays.fill(dp, amount + 1);
        Arrays.fill(parent, -1);
        dp[0] = 0;

        for (int i = 1; i <= amount; i++) {
            for (int coin : coins) {
                if (coin <= i && dp[i - coin] + 1 < dp[i]) {
                    dp[i] = dp[i - coin] + 1;
                    parent[i] = coin;
                }
            }
        }

        if (dp[amount] > amount) return List.of();

        List<Integer> result = new ArrayList<>();
        int current = amount;
        while (current > 0) {
            result.add(parent[current]);
            current -= parent[current];
        }
        return result;
    }

    // ===== Longest Increasing Subsequence =====

    /**
     * Length of the longest strictly increasing subsequence.
     * O(n^2) DP approach.
     *
     * @param nums input array
     * @return length of LIS
     */
    public static int longestIncreasingSubsequence(int[] nums) {
        int n = nums.length;
        if (n == 0) return 0;

        int[] dp = new int[n];
        Arrays.fill(dp, 1);

        for (int i = 1; i < n; i++) {
            for (int j = 0; j < i; j++) {
                if (nums[j] < nums[i]) {
                    dp[i] = Math.max(dp[i], dp[j] + 1);
                }
            }
        }

        int maxLen = 0;
        for (int len : dp) {
            maxLen = Math.max(maxLen, len);
        }
        return maxLen;
    }

    /**
     * LIS using binary search with patience sorting - O(n log n).
     *
     * @param nums input array
     * @return length of LIS
     */
    public static int longestIncreasingSubsequenceOptimal(int[] nums) {
        List<Integer> tails = new ArrayList<>();

        for (int num : nums) {
            int pos = Collections.binarySearch(tails, num);
            if (pos < 0) {
                pos = -(pos + 1);
            }
            if (pos == tails.size()) {
                tails.add(num);
            } else {
                tails.set(pos, num);
            }
        }
        return tails.size();
    }

    // ===== Edit Distance =====

    /**
     * Minimum edit distance (Levenshtein distance) between two strings.
     * Operations: insert, delete, replace (each cost 1).
     *
     * @param word1 first string
     * @param word2 second string
     * @return minimum number of operations
     */
    public static int editDistance(String word1, String word2) {
        int m = word1.length();
        int n = word2.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (word1.charAt(i - 1) == word2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = 1 + Math.min(
                        dp[i - 1][j - 1], // replace
                        Math.min(dp[i - 1][j], dp[i][j - 1]) // delete, insert
                    );
                }
            }
        }
        return dp[m][n];
    }

    public static void main(String[] args) {
        System.out.println("=== Dynamic Programming Demo ===\n");

        // Fibonacci
        System.out.println("--- Fibonacci ---");
        System.out.println("fib(10) memoized:  " + fibonacciMemoized(10));
        System.out.println("fib(10) tabulated: " + fibonacciTabulation(10));
        System.out.println("fib(10) optimized: " + fibonacciOptimized(10));

        // Coin Change
        System.out.println("\n--- Coin Change ---");
        int[] coins = {1, 5, 10, 25};
        int amount = 30;
        System.out.println("Coins: " + Arrays.toString(coins) + ", Amount: " + amount);
        System.out.println("Min coins: " + coinChange(coins, amount));
        System.out.println("Coins used: " + coinChangePath(coins, amount));
        System.out.println("Number of ways: " + coinChangeWays(coins, amount));

        // LIS
        System.out.println("\n--- Longest Increasing Subsequence ---");
        int[] lisInput = {10, 9, 2, 5, 3, 7, 101, 18};
        System.out.println("Input: " + Arrays.toString(lisInput));
        System.out.println("LIS length (O(n^2)): " + longestIncreasingSubsequence(lisInput));
        System.out.println("LIS length (O(n log n)): " + longestIncreasingSubsequenceOptimal(lisInput));

        // Edit Distance
        System.out.println("\n--- Edit Distance ---");
        String s1 = "kitten", s2 = "sitting";
        System.out.println("\"" + s1 + "\" -> \"" + s2 + "\": " + editDistance(s1, s2));
        String s3 = "sunday", s4 = "saturday";
        System.out.println("\"" + s3 + "\" -> \"" + s4 + "\": " + editDistance(s3, s4));
    }
}
