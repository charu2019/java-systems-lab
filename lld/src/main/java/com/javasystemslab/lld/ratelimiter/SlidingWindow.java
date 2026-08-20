package com.javasystemslab.lld.ratelimiter;

import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding window log rate limiter.
 * Tracks timestamps of requests in a TreeMap per client and counts
 * requests within the current time window.
 *
 * <p>This provides an accurate count of requests without the boundary issues
 * of fixed windows. Memory usage is proportional to the number of requests
 * in the window.
 *
 * <p>Usage example:
 * <pre>{@code
 * SlidingWindow limiter = new SlidingWindow(10, 60_000); // 10 requests per 60 seconds
 * limiter.allowRequest("client1");
 * }</pre>
 */
public class SlidingWindow implements RateLimiter {

    private final int maxRequests;
    private final long windowSizeMs;
    private final Map<String, TreeMap<Long, Integer>> requestLogs;
    private final Map<String, Integer> requestCounts;

    /**
     * Creates a SlidingWindow rate limiter.
     *
     * @param maxRequests  maximum requests allowed in the window
     * @param windowSizeMs window size in milliseconds
     */
    public SlidingWindow(int maxRequests, long windowSizeMs) {
        this.maxRequests = maxRequests;
        this.windowSizeMs = windowSizeMs;
        this.requestLogs = new ConcurrentHashMap<>();
        this.requestCounts = new ConcurrentHashMap<>();
    }

    /**
     * Creates a SlidingWindow with window specified in seconds.
     *
     * @param maxRequests  maximum requests allowed in the window
     * @param windowSeconds window size in seconds
     */
    public SlidingWindow(int maxRequests, int windowSeconds) {
        this(maxRequests, windowSeconds * 1000L);
    }

    @Override
    public boolean allowRequest(String clientId) {
        long now = System.currentTimeMillis();
        long windowStart = now - windowSizeMs;

        TreeMap<Long, Integer> log = requestLogs.computeIfAbsent(
                clientId, k -> new TreeMap<>());

        synchronized (log) {
            // Remove expired entries
            log.headMap(windowStart).clear();

            // Count current requests in window
            int currentCount = log.values().stream().mapToInt(Integer::intValue).sum();

            if (currentCount < maxRequests) {
                log.merge(now, 1, Integer::sum);
                requestCounts.put(clientId, log.values().stream()
                        .mapToInt(Integer::intValue).sum());
                return true;
            }
            return false;
        }
    }

    /**
     * Returns the number of requests in the current window for a client.
     *
     * @param clientId the client identifier
     * @return number of requests in the window
     */
    public int getCurrentCount(String clientId) {
        TreeMap<Long, Integer> log = requestLogs.get(clientId);
        if (log == null) return 0;

        long now = System.currentTimeMillis();
        long windowStart = now - windowSizeMs;

        synchronized (log) {
            log.headMap(windowStart).clear();
            return log.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    /**
     * Returns remaining allowed requests for a client.
     *
     * @param clientId the client identifier
     * @return remaining requests allowed
     */
    public int getRemainingRequests(String clientId) {
        return Math.max(0, maxRequests - getCurrentCount(clientId));
    }

    /**
     * Resets the rate limiter state for a client.
     *
     * @param clientId the client to reset
     */
    public void reset(String clientId) {
        requestLogs.remove(clientId);
        requestCounts.remove(clientId);
    }

    /**
     * Demo of the sliding window rate limiter.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Sliding Window Rate Limiter Demo ===\n");

        SlidingWindow limiter = new SlidingWindow(5, 10); // 5 requests per 10 seconds

        String client = "user-1";
        System.out.println("Max requests: 5 per 10-second window\n");

        System.out.println("Phase 1: Rapid requests");
        for (int i = 1; i <= 7; i++) {
            boolean allowed = limiter.allowRequest(client);
            System.out.printf("  Request %d: %s (in window: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    limiter.getCurrentCount(client),
                    limiter.getRemainingRequests(client));
        }

        System.out.println("\nPhase 2: Waiting for window to slide...");
        System.out.println("Waiting 3 seconds...");
        Thread.sleep(3000);

        System.out.println("\nAfter 3 seconds:");
        for (int i = 8; i <= 10; i++) {
            boolean allowed = limiter.allowRequest(client);
            System.out.printf("  Request %d: %s (in window: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    limiter.getCurrentCount(client),
                    limiter.getRemainingRequests(client));
        }

        System.out.println("\nPhase 3: Reset and retry");
        limiter.reset(client);
        System.out.println("After reset:");
        for (int i = 11; i <= 13; i++) {
            boolean allowed = limiter.allowRequest(client);
            System.out.printf("  Request %d: %s (in window: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    limiter.getCurrentCount(client),
                    limiter.getRemainingRequests(client));
        }
    }
}
