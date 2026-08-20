package com.javasystemslab.algorithms.dp;

import java.util.*;

/**
 * Longest Common Subsequence (LCS) and Longest Common Substring problems.
 * Provides recursive and DP tabulation approaches with subsequence reconstruction.
 */
public class LCS {

    /**
     * LCS length using recursive memoization.
     *
     * @param s1 first string
     * @param s2 second string
     * @return length of longest common subsequence
     */
    public static int lcsMemoized(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] memo = new int[m + 1][n + 1];
        for (int[] row : memo) Arrays.fill(row, -1);
        return lcsRec(s1, s2, m, n, memo);
    }

    private static int lcsRec(String s1, String s2, int i, int j, int[][] memo) {
        if (i == 0 || j == 0) return 0;
        if (memo[i][j] != -1) return memo[i][j];

        if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
            memo[i][j] = 1 + lcsRec(s1, s2, i - 1, j - 1, memo);
        } else {
            memo[i][j] = Math.max(lcsRec(s1, s2, i - 1, j, memo),
                                   lcsRec(s1, s2, i, j - 1, memo));
        }
        return memo[i][j];
    }

    /**
     * LCS length using DP tabulation.
     *
     * @param s1 first string
     * @param s2 second string
     * @return length of longest common subsequence
     */
    public static int lcsTabulation(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp[m][n];
    }

    /**
     * Reconstructs the LCS string itself.
     *
     * @param s1 first string
     * @param s2 second string
     * @return the longest common subsequence string
     */
    public static String lcsReconstruct(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }

        StringBuilder lcs = new StringBuilder();
        int i = m, j = n;
        while (i > 0 && j > 0) {
            if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                lcs.append(s1.charAt(i - 1));
                i--;
                j--;
            } else if (dp[i - 1][j] > dp[i][j - 1]) {
                i--;
            } else {
                j--;
            }
        }
        return lcs.reverse().toString();
    }

    /**
     * Space-optimized LCS length using two rows.
     */
    public static int lcsOptimized(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[] prev = new int[n + 1];
        int[] curr = new int[n + 1];

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    curr[j] = prev[j - 1] + 1;
                } else {
                    curr[j] = Math.max(prev[j], curr[j - 1]);
                }
            }
            int[] temp = prev;
            prev = curr;
            curr = temp;
            Arrays.fill(curr, 0);
        }
        return prev[n];
    }

    /**
     * Longest Common Substring length.
     *
     * @param s1 first string
     * @param s2 second string
     * @return length of longest common substring
     */
    public static int longestCommonSubstring(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];
        int maxLen = 0;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                    maxLen = Math.max(maxLen, dp[i][j]);
                }
            }
        }
        return maxLen;
    }

    /**
     * Returns the longest common substring itself.
     */
    public static String longestCommonSubstringReconstruct(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];
        int maxLen = 0;
        int endIndex = 0;

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                    if (dp[i][j] > maxLen) {
                        maxLen = dp[i][j];
                        endIndex = i;
                    }
                }
            }
        }
        return s1.substring(endIndex - maxLen, endIndex);
    }

    public static void main(String[] args) {
        System.out.println("=== Longest Common Subsequence Demo ===\n");

        String s1 = "ABCBDAB";
        String s2 = "BDCABA";

        System.out.println("s1: \"" + s1 + "\"");
        System.out.println("s2: \"" + s2 + "\"\n");

        System.out.println("LCS length (memoized):    " + lcsMemoized(s1, s2));
        System.out.println("LCS length (tabulation):  " + lcsTabulation(s1, s2));
        System.out.println("LCS length (optimized):   " + lcsOptimized(s1, s2));
        System.out.println("LCS string:               \"" + lcsReconstruct(s1, s2) + "\"");

        System.out.println("\n--- Longest Common Substring ---");
        String s3 = "GeeksforGeeks";
        String s4 = "GeeksQuiz";
        System.out.println("s1: \"" + s3 + "\"");
        System.out.println("s2: \"" + s4 + "\"");
        System.out.println("LCS substring length: " + longestCommonSubstring(s3, s4));
        System.out.println("LCS substring:        \"" + longestCommonSubstringReconstruct(s3, s4) + "\"");
    }
}
