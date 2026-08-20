package com.javasystemslab.algorithms.strings;

import java.util.*;

/**
 * String matching algorithms for finding all occurrences of a pattern in a text.
 * Includes naive brute-force approach and Boyer-Moore pattern matching.
 */
public class StringMatching {

    /**
     * Naive string matching - O(n*m) worst case.
     * Slides the pattern one character at a time and checks for match.
     *
     * @param text    the text to search in
     * @param pattern the pattern to search for
     * @return list of all starting indices where the pattern matches
     */
    public static List<Integer> naiveMatch(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        for (int i = 0; i <= n - m; i++) {
            int j;
            for (j = 0; j < m; j++) {
                if (text.charAt(i + j) != pattern.charAt(j)) {
                    break;
                }
            }
            if (j == m) {
                matches.add(i);
            }
        }
        return matches;
    }

    /**
     * Boyer-Moore pattern matching with bad character heuristic.
     * Skips characters based on mismatch information, achieving sub-linear time in practice.
     *
     * @param text    the text to search in
     * @param pattern the pattern to search for
     * @return list of all starting indices where the pattern matches
     */
    public static List<Integer> boyerMoore(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        // Precompute last occurrence of each character in pattern
        int[] lastOccurrence = new int[256];
        Arrays.fill(lastOccurrence, -1);
        for (int i = 0; i < m; i++) {
            lastOccurrence[pattern.charAt(i)] = i;
        }

        int i = 0;
        while (i <= n - m) {
            int j = m - 1;

            while (j >= 0 && pattern.charAt(j) == text.charAt(i + j)) {
                j--;
            }

            if (j < 0) {
                matches.add(i);
                // Skip by 1 if pattern has repeated characters at end
                i += (i + m < n) ? m - lastOccurrence[text.charAt(i + m)] : 1;
            } else {
                // Skip based on bad character heuristic
                char badChar = text.charAt(i + j);
                i += Math.max(1, j - lastOccurrence[badChar]);
            }
        }
        return matches;
    }

    /**
     * Optimized naive match with early termination.
     * Skips ahead when first character mismatches.
     */
    public static List<Integer> naiveMatchOptimized(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        char firstChar = pattern.charAt(0);
        for (int i = 0; i <= n - m; i++) {
            if (text.charAt(i) == firstChar) {
                int j;
                for (j = 1; j < m; j++) {
                    if (text.charAt(i + j) != pattern.charAt(j)) {
                        break;
                    }
                }
                if (j == m) {
                    matches.add(i);
                }
            }
        }
        return matches;
    }

    public static void main(String[] args) {
        System.out.println("=== String Matching Demo ===\n");

        String text = "ABABDABACDABABCABAB";
        String pattern = "ABABCABAB";

        System.out.println("Text:    \"" + text + "\"");
        System.out.println("Pattern: \"" + pattern + "\"\n");

        List<Integer> naive = naiveMatch(text, pattern);
        System.out.println("Naive matches:       " + naive);

        List<Integer> naiveOpt = naiveMatchOptimized(text, pattern);
        System.out.println("Naive (optimized):   " + naiveOpt);

        List<Integer> bm = boyerMoore(text, pattern);
        System.out.println("Boyer-Moore matches: " + bm);

        // Multiple occurrences
        String text2 = "AABAACAADAABAABA";
        String pattern2 = "AABA";
        System.out.println("\nText:    \"" + text2 + "\"");
        System.out.println("Pattern: \"" + pattern2 + "\"");
        System.out.println("Naive matches:       " + naiveMatch(text2, pattern2));
        System.out.println("Boyer-Moore matches: " + boyerMoore(text2, pattern2));
    }
}
