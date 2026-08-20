package com.javasystemslab.algorithms.strings;

import java.util.*;

/**
 * Rabin-Karp pattern matching algorithm using rolling hash.
 * Uses hash comparison for O(1) substring comparison on average.
 * Handles hash collisions by verifying actual characters when hashes match.
 * Expected time complexity: O(n + m) with good hash function.
 */
public class RabinKarp {

    private static final int BASE = 256;
    private static final int MOD = 1_000_000_007;

    /**
     * Rabin-Karp pattern matching with single hash.
     *
     * @param text    the text to search in
     * @param pattern the pattern to search for
     * @return list of all starting indices where the pattern matches
     */
    public static List<Integer> rabinKarp(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        long patternHash = computeHash(pattern, m);
        long textHash = computeHash(text.substring(0, m), m);
        long basePowerM = power(BASE, m - 1, MOD);

        if (patternHash == textHash && verify(text, pattern, 0)) {
            matches.add(0);
        }

        for (int i = 1; i <= n - m; i++) {
            // Rolling hash: remove leading char, add trailing char
            textHash = (textHash - text.charAt(i - 1) * basePowerM % MOD + MOD) % MOD;
            textHash = (textHash * BASE + text.charAt(i + m - 1)) % MOD;

            if (patternHash == textHash) {
                if (verify(text, pattern, i)) {
                    matches.add(i);
                }
            }
        }
        return matches;
    }

    /**
     * Rabin-Karp with double hashing for collision resistance.
     *
     * @param text    the text to search in
     * @param pattern the pattern to search for
     * @return list of all starting indices where the pattern matches
     */
    public static List<Integer> rabinKarpDoubleHash(String text, String pattern) {
        List<Integer> matches = new ArrayList<>();
        int n = text.length();
        int m = pattern.length();

        if (m == 0 || m > n) return matches;

        final int MOD2 = 1_000_000_009;
        long[] patternHash = {computeHash(pattern, m, MOD), computeHash(pattern, m, MOD2)};
        long[] textHash = {
            computeHash(text.substring(0, m), m, MOD),
            computeHash(text.substring(0, m), m, MOD2)
        };
        long basePowerM1 = power(BASE, m - 1, MOD);
        long basePowerM2 = power(BASE, m - 1, MOD2);

        if (patternHash[0] == textHash[0] && patternHash[1] == textHash[1]
                && verify(text, pattern, 0)) {
            matches.add(0);
        }

        for (int i = 1; i <= n - m; i++) {
            textHash[0] = (textHash[0] - text.charAt(i - 1) * basePowerM1 % MOD + MOD) % MOD;
            textHash[0] = (textHash[0] * BASE + text.charAt(i + m - 1)) % MOD;

            textHash[1] = (textHash[1] - text.charAt(i - 1) * basePowerM2 % MOD2 + MOD2) % MOD2;
            textHash[1] = (textHash[1] * BASE + text.charAt(i + m - 1)) % MOD2;

            if (patternHash[0] == textHash[0] && patternHash[1] == textHash[1]) {
                if (verify(text, pattern, i)) {
                    matches.add(i);
                }
            }
        }
        return matches;
    }

    private static long computeHash(String s, int length) {
        return computeHash(s, length, MOD);
    }

    private static long computeHash(String s, int length, int mod) {
        long hash = 0;
        for (int i = 0; i < length; i++) {
            hash = (hash * BASE + s.charAt(i)) % mod;
        }
        return hash;
    }

    private static boolean verify(String text, String pattern, int startIndex) {
        for (int j = 0; j < pattern.length(); j++) {
            if (text.charAt(startIndex + j) != pattern.charAt(j)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Modular exponentiation: (base^exp) % mod.
     */
    private static long power(long base, long exp, long mod) {
        long result = 1;
        base %= mod;
        while (exp > 0) {
            if ((exp & 1) == 1) {
                result = (result * base) % mod;
            }
            base = (base * base) % mod;
            exp >>= 1;
        }
        return result;
    }

    /**
     * Computes rolling hash for a substring (for external use).
     */
    public static long getHash(String s) {
        long hash = 0;
        for (char c : s.toCharArray()) {
            hash = (hash * BASE + c) % MOD;
        }
        return hash;
    }

    public static void main(String[] args) {
        System.out.println("=== Rabin-Karp Algorithm Demo ===\n");

        String text = "ABABDABACDABABCABAB";
        String pattern = "ABABCABAB";

        System.out.println("Text:    \"" + text + "\"");
        System.out.println("Pattern: \"" + pattern + "\"\n");

        List<Integer> singleHash = rabinKarp(text, pattern);
        System.out.println("Single hash matches: " + singleHash);

        List<Integer> doubleHash = rabinKarpDoubleHash(text, pattern);
        System.out.println("Double hash matches: " + doubleHash);

        // Demo with multiple occurrences
        String text2 = "AABAACAADAABAABA";
        String pattern2 = "AABA";

        System.out.println("\n\nText:    \"" + text2 + "\"");
        System.out.println("Pattern: \"" + pattern2 + "\"");
        System.out.println("Single hash matches: " + rabinKarp(text2, pattern2));
        System.out.println("Double hash matches: " + rabinKarpDoubleHash(text2, pattern2));

        // Hash computation demo
        System.out.println("\nHash of \"hello\": " + getHash("hello"));
        System.out.println("Hash of \"world\": " + getHash("world"));
    }
}
