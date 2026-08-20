package com.javasystemslab.systemdesign.urlshortener;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates short URL codes using base62 encoding of hash digests.
 * Thread-safe: all stateless operations; instance is reusable across threads.
 */
public final class HashGenerator {

    private static final String BASE62_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private static final int DEFAULT_CODE_LENGTH = 7;
    private static final int MIN_CODE_LENGTH = 6;
    private static final int MAX_CODE_LENGTH = 8;

    private final MessageDigest digest;

    /**
     * Creates a new HashGenerator using SHA-256 as the underlying hash algorithm.
     */
    public HashGenerator() {
        try {
            this.digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Generates a short code for the given URL.
     *
     * @param url the original URL to shorten
     * @return a base62-encoded short code of length 6–8
     * @throws IllegalArgumentException if url is null or blank
     */
    public String generate(String url) {
        validateUrl(url);
        return encodeToBase62(hash(url.getBytes(StandardCharsets.UTF_8)), DEFAULT_CODE_LENGTH);
    }

    /**
     * Generates a short code for the given URL with an additional salt for uniqueness.
     * Useful when the same URL needs multiple short codes.
     *
     * @param url  the original URL to shorten
     * @param salt a non-null salt string appended to the URL before hashing
     * @return a base62-encoded short code of length 6–8
     * @throws IllegalArgumentException if url or salt is null/blank
     */
    public String generateWithSalt(String url, String salt) {
        validateUrl(url);
        if (salt == null || salt.isBlank()) {
            throw new IllegalArgumentException("Salt must not be null or blank");
        }
        String salted = url + salt;
        return encodeToBase62(hash(salted.getBytes(StandardCharsets.UTF_8)), DEFAULT_CODE_LENGTH);
    }

    /**
     * Generates a short code with a specific length.
     *
     * @param url    the original URL
     * @param length desired code length (clamped to 6–8)
     * @return a base62-encoded short code
     */
    public String generate(String url, int length) {
        validateUrl(url);
        int clamped = Math.max(MIN_CODE_LENGTH, Math.min(MAX_CODE_LENGTH, length));
        return encodeToBase62(hash(url.getBytes(StandardCharsets.UTF_8)), clamped);
    }

    /**
     * Generates a random salt suitable for use with {@link #generateWithSalt}.
     *
     * @return a random 8-character alphanumeric salt
     */
    public static String generateRandomSalt() {
        var random = ThreadLocalRandom.current();
        var sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(BASE62_CHARS.charAt(random.nextInt(BASE62_CHARS.length())));
        }
        return sb.toString();
    }

    private byte[] hash(byte[] input) {
        synchronized (digest) {
            digest.reset();
            return digest.digest(input);
        }
    }

    private static String encodeToBase62(byte[] bytes, int length) {
        long value = 0;
        for (int i = 0; i < Math.min(bytes.length, 8); i++) {
            value = (value << 8) | (bytes[i] & 0xFF);
        }
        value = Math.abs(value);

        var sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(BASE62_CHARS.charAt((int) (value % BASE62_CHARS.length())));
            value /= BASE62_CHARS.length();
        }
        return sb.toString();
    }

    private static void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL must not be null or blank");
        }
    }

    public static void main(String[] args) {
        var generator = new HashGenerator();

        String url = "https://example.com/very/long/path/to/resource?id=42&lang=en";

        System.out.println("=== HashGenerator Demo ===");

        String code1 = generator.generate(url);
        System.out.printf("generate(\"%s\")        -> %s%n", url, code1);

        String code2 = generator.generate(url);
        System.out.printf("generate (same url)    -> %s (may differ due to threading)%n", code2);

        String saltedCode = generator.generateWithSalt(url, "promo2024");
        System.out.printf("generateWithSalt(...)   -> %s%n", saltedCode);

        String shortCode = generator.generate(url, 6);
        System.out.printf("generate(url, 6)        -> %s%n", shortCode);

        String longCode = generator.generate(url, 8);
        System.out.printf("generate(url, 8)        -> %s%n", longCode);

        System.out.printf("Random salt:            -> %s%n", HashGenerator.generateRandomSalt());

        System.out.println("\nThread-safety test (10k concurrent calls):");
        var seen = java.util.concurrent.ConcurrentHashMap.<String>newKeySet();
        var executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var latch = new java.util.concurrent.CountDownLatch(10_000);
            for (int i = 0; i < 10_000; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        String c = generator.generate("https://example.com/" + idx);
                        seen.add(c);
                    } finally {
                        latch.countDown();
                    }
                });
            }
            latch.await();
            System.out.printf("  Unique codes generated: %d%n", seen.size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }
    }
}
