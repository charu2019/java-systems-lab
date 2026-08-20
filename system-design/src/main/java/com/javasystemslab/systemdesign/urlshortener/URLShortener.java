package com.javasystemslab.systemdesign.urlshortener;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Main URL shortener service orchestrating hash generation, storage, and rate limiting.
 * Includes a simple token bucket rate limiter for request throttling.
 */
public class URLShortener {

    private final HashGenerator hashGenerator;
    private final URLStore urlStore;
    private final RateLimiter rateLimiter;

    /** Maximum number of URL shortening attempts before falling back to salt-based generation. */
    private static final int MAX_COLLISION_RETRIES = 3;

    /**
     * Creates a new URLShortener with default settings.
     *
     * @param requestsPerSecond  max shortening requests per second per client
     * @param storeCleanupSeconds interval for expired URL cleanup (0 to disable)
     */
    public URLShortener(int requestsPerSecond, int storeCleanupSeconds) {
        this.hashGenerator = new HashGenerator();
        this.urlStore = new URLStore(storeCleanupSeconds);
        this.rateLimiter = new RateLimiter(requestsPerSecond);
    }

    /** Creates a URLShortener with 10 req/s limit and no auto-cleanup. */
    public URLShortener() {
        this(10, 0);
    }

    /**
     * Shortens a URL with the specified validity duration.
     *
     * @param url        the URL to shorten
     * @param validity   how long the short URL should remain valid (null = no expiry)
     * @param clientIp   the client's IP for rate limiting and tracking
     * @return the generated short code
     * @throws RateLimitExceededException if the client exceeds the rate limit
     * @throws IllegalArgumentException   if the URL is invalid
     */
    public String shortenUrl(String url, Duration validity, String clientIp) {
        Objects.requireNonNull(url, "URL must not be null");

        if (!rateLimiter.allowRequest(clientIp)) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded for IP: " + clientIp + ". Try again later.");
        }

        String code = generateUniqueCode(url);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = validity != null ? now.plus(validity) : null;

        var shortUrl = new ShortURL(code, url, now, expiry, clientIp);
        urlStore.save(shortUrl);

        System.out.printf("[URLShortener] Created: %s -> %s (expires: %s)%n", code, url, expiry);
        return code;
    }

    /**
     * Shortens a URL with no expiry.
     */
    public String shortenUrl(String url, String clientIp) {
        return shortenUrl(url, null, clientIp);
    }

    /**
     * Expands a short code back to the original URL.
     * Increments click count on successful lookup.
     *
     * @param shortCode the short code to expand
     * @return the original URL
     * @throws NoSuchElementException if the short code is not found
     * @throws URLExpiredException    if the short URL has expired
     */
    public String expandUrl(String shortCode) {
        Objects.requireNonNull(shortCode, "Short code must not be null");

        ShortURL shortUrl = urlStore.findByCode(shortCode)
                .orElseThrow(() -> new NoSuchElementException("Short code not found: " + shortCode));

        if (shortUrl.isExpired()) {
            throw new URLExpiredException("Short URL has expired: " + shortCode);
        }

        shortUrl.incrementClicks();
        return shortUrl.originalUrl();
    }

    /**
     * Gets statistics for a short URL.
     *
     * @param shortCode the short code
     * @return a map of stat key-value pairs
     */
    public Map<String, Object> getUrlStats(String shortCode) {
        ShortURL shortUrl = urlStore.findByCode(shortCode)
                .orElseThrow(() -> new NoSuchElementException("Short code not found: " + shortCode));

        var stats = new LinkedHashMap<String, Object>();
        stats.put("shortCode", shortUrl.shortCode());
        stats.put("originalUrl", shortUrl.originalUrl());
        stats.put("clickCount", shortUrl.clickCount());
        stats.put("createdAt", shortUrl.createdAt());
        stats.put("expiryDate", shortUrl.expiryDate());
        stats.put("isExpired", shortUrl.isExpired());
        stats.put("creatorIp", shortUrl.creatorIp());
        return stats;
    }

    /**
     * Deletes a short URL.
     *
     * @param shortCode the code to delete
     * @return true if deleted successfully
     */
    public boolean deleteUrl(String shortCode) {
        boolean deleted = urlStore.delete(shortCode);
        if (deleted) {
            System.out.printf("[URLShortener] Deleted: %s%n", shortCode);
        }
        return deleted;
    }

    /**
     * Triggers cleanup of expired URLs.
     *
     * @return list of removed expired entries
     */
    public List<ShortURL> cleanupExpiredUrls() {
        return urlStore.cleanupExpiredUrls();
    }

    /**
     * Returns the current store size.
     */
    public int getStoreSize() {
        return urlStore.size();
    }

    private String generateUniqueCode(String url) {
        for (int i = 0; i < MAX_COLLISION_RETRIES; i++) {
            String code = (i == 0)
                    ? hashGenerator.generate(url)
                    : hashGenerator.generateWithSalt(url, HashGenerator.generateRandomSalt());

            if (urlStore.findByCode(code).isEmpty()) {
                return code;
            }
        }
        // Final fallback: use a UUID-based suffix
        String fallbackCode = hashGenerator.generateWithSalt(url, UUID.randomUUID().toString());
        return fallbackCode.substring(0, Math.min(8, fallbackCode.length()));
    }

    public void shutdown() {
        urlStore.shutdown();
    }

    // ─── Inner Classes ──────────────────────────────────────────────────

    /**
     * Simple token bucket rate limiter per client.
     */
    static class RateLimiter {
        private final int maxTokens;
        private final ConcurrentHashMap<String, TokenBucket> buckets;

        RateLimiter(int requestsPerSecond) {
            this.maxTokens = requestsPerSecond;
            this.buckets = new ConcurrentHashMap<>();
        }

        boolean allowRequest(String clientId) {
            var bucket = buckets.computeIfAbsent(clientId,
                    k -> new TokenBucket(maxTokens, maxTokens));
            return bucket.tryConsume();
        }

        static class TokenBucket {
            private int tokens;
            private final int maxTokens;
            private long lastRefillTime;

            TokenBucket(int maxTokens, int initialTokens) {
                this.maxTokens = maxTokens;
                this.tokens = initialTokens;
                this.lastRefillTime = System.currentTimeMillis();
            }

            synchronized boolean tryConsume() {
                refill();
                if (tokens > 0) {
                    tokens--;
                    return true;
                }
                return false;
            }

            private void refill() {
                long now = System.currentTimeMillis();
                long elapsed = now - lastRefillTime;
                int newTokens = (int) (elapsed / 1000) * maxTokens;
                if (newTokens > 0) {
                    tokens = Math.min(maxTokens, tokens + newTokens);
                    lastRefillTime = now;
                }
            }
        }
    }

    /** Thrown when a client exceeds the rate limit. */
    public static class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) { super(message); }
    }

    /** Thrown when a short URL has expired. */
    public static class URLExpiredException extends RuntimeException {
        public URLExpiredException(String message) { super(message); }
    }

    // ─── Demo ───────────────────────────────────────────────────────────

    public static void main(String[] args) {
        System.out.println("=== URLShortener Demo ===\n");

        var shortener = new URLShortener(5, 0);

        // --- Shorten URLs ---
        System.out.println("--- Shortening URLs ---");
        String code1 = shortener.shortenUrl("https://www.example.com/products/item/12345?ref=catalog", Duration.ofDays(30), "192.168.1.10");
        String code2 = shortener.shortenUrl("https://docs.oracle.com/en/java/javase/21/language/", Duration.ofDays(7), "10.0.0.5");
        String code3 = shortener.shortenUrl("https://github.com/eclipse/jetty.project", null, "172.16.0.1");

        System.out.printf("  Total URLs stored: %d%n%n", shortener.getStoreSize());

        // --- Expand URLs ---
        System.out.println("--- Expanding URLs ---");
        String expanded1 = shortener.expandUrl(code1);
        System.out.printf("  %s -> %s%n", code1, expanded1);

        String expanded2 = shortener.expandUrl(code2);
        System.out.printf("  %s -> %s%n%n", code2, expanded2);

        // --- Click tracking ---
        System.out.println("--- Click Tracking ---");
        for (int i = 0; i < 5; i++) {
            shortener.expandUrl(code1);
        }
        Map<String, Object> stats1 = shortener.getUrlStats(code1);
        System.out.printf("  Stats for %s: clicks=%d%n%n", code1, stats1.get("clickCount"));

        // --- URL Stats ---
        System.out.println("--- URL Stats ---");
        shortener.getUrlStats(code2).forEach((k, v) ->
                System.out.printf("  %-12s: %s%n", k, v));
        System.out.println();

        // --- Delete URL ---
        System.out.println("--- Delete URL ---");
        shortener.deleteUrl(code3);
        System.out.printf("  Store size after delete: %d%n%n", shortener.getStoreSize());

        // --- Error handling ---
        System.out.println("--- Error Handling ---");
        try {
            shortener.expandUrl("nonexistent");
        } catch (NoSuchElementException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        try {
            shortener.shortenUrl("https://example.com", Duration.ofSeconds(-1), "192.168.1.10");
            shortener.expandUrl(shortener.shortenUrl("https://example.com", Duration.ofSeconds(1), "test"));
            Thread.sleep(2000);
            // The URL should be expired now - expandUrl will throw
        } catch (Exception e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }
        System.out.println();

        // --- Cleanup ---
        System.out.println("--- Cleanup Expired URLs ---");
        var cleaned = shortener.cleanupExpiredUrls();
        System.out.printf("  Cleaned %d expired URLs%n", cleaned.size());

        shortener.shutdown();
    }
}
