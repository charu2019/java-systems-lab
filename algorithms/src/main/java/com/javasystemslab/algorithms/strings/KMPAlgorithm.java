package com.javasystemslab.algorithms.strings;

import java.util.*;

/**
 * Knuth-Morris-Pratt (KMP) pattern matching algorithm.
 * Uses a failure function (partial match table) to achieve O(n+m) time complexity.
 * Avoids redundant comparisons by leveraging previously matched characters.
 */
public class KMPAlgorithm {

    /**
     * Builds the failure function (partial match table) for the pattern.
     * failure[i] = length of longest proper prefix of pattern[0..i]
     *              which is also a suffix of pattern[0..i].
     *
     * @param pattern the pattern string
     * @return failure function array
     */
    public static int[] buildFailureFunction(String pattern) {
        int m = pattern.length();
        int[] failure = new int[m];
        failure[0] = 0;

        int len = 0;
        int i = 1;
        while (i < m) {
            if (pattern.charAt(i) == pattern.charAt(len)) {
                len++;
                failure[i] = len;
                i++;
            } else {
                if (len != 0) {
                    len = failure[len - 1];
                } else {
                    failure[i] = 0;
                    i++;
                }
            }
        }
        return failure;
    }

    /**
     * KMP pattern matching algorithm.
     *
     * @param text    the text to search in
     * @param pattern the pattern to search for
     * @return list of all starting indices where the pattern matches
     */
    public static List<Integer> kmpSearch(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        int[] failure = buildFailureFunction(pattern);

        int i = 0; // index for text
        int j = 0; // index for pattern

        while (i < n) {
            if (text.charAt(i) == pattern.charAt(j)) {
                i++;
                j++;
                if (j == m) {
                    matches.add(i - j);
                    j = failure[j - 1];
                }
            } else {
                if (j != 0) {
                    j = failure[j - 1];
                } else {
                    i++;
                }
            }
        }
        return matches;
    }

    /**
     * KMP-based string contains check (no index list).
     */
    public static boolean contains(String text, String pattern) {
        int n = text.length();
        int m = pattern.length();
        if (m == 0) return true;
        if (m > n) return false;

        int[] failure = buildFailureFunction(pattern);
        int i = 0, j = 0;

        while (i < n) {
            if (text.charAt(i) == pattern.charAt(j)) {
                i++;
                j++;
                if (j == m) return true;
            } else {
                if (j != 0) {
                    j = failure[j - 1];
                } else {
                    i++;
                }
            }
        }
        return false;
    }

    /**
     * Prints the failure function array for debugging/visualization.
     */
    public static void printFailureFunction(String pattern) {
        int[] failure = buildFailureFunction(pattern);
        System.out.println("Pattern: " + pattern);
        System.out.print("Index:   ");
        for (int i = 0; i < pattern.length(); i++) {
            System.out.printf("%3d", i);
        }
        System.out.println();
        System.out.print("Char:    ");
        for (int i = 0; i < pattern.length(); i++) {
            System.out.printf("%3c", pattern.charAt(i));
        }
        System.out.println();
        System.out.print("Failure: ");
        for (int f : failure) {
            System.out.printf("%3d", f);
        }
        System.out.println();
    }

    public static void main(String[] args) {
        System.out.println("=== KMP Algorithm Demo ===\n");

        // Demo 1: Basic pattern matching
        String text = "ABABDABACDABABCABAB";
        String pattern = "ABABCABAB";

        System.out.println("Text:    \"" + text + "\"");
        System.out.println("Pattern: \"" + pattern + "\"\n");

        printFailureFunction(pattern);
        System.out.println("\nKMP matches: " + kmpSearch(text, pattern));
        System.out.println("Contains pattern: " + contains(text, pattern));

        // Demo 2: Repeated pattern
        String text2 = "AAAAABAAABA";
        String pattern2 = "AAABA";

        System.out.println("\n\nText:    \"" + text2 + "\"");
        System.out.println("Pattern: \"" + pattern2 + "\"\n");

        printFailureFunction(pattern2);
        System.out.println("\nKMP matches: " + kmpSearch(text2, pattern2));

        // Demo 3: No match
        String text3 = "ABCDEFG";
        String pattern3 = "XYZ";

        System.out.println("\n\nText:    \"" + text3 + "\"");
        System.out.println("Pattern: \"" + pattern3 + "\"");
        System.out.println("KMP matches: " + kmpSearch(text3, pattern3));
        System.out.println("Contains pattern: " + contains(text3, pattern3));
    }
}
