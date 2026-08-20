package com.javasystemslab.lld.ratelimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Token bucket rate limiter implementation.
 * Tokens are added at a fixed rate up to a maximum capacity.
 * Each request consumes one token; requests are rejected when no tokens remain.
 *
 * <p>This implementation is thread-safe using ReentrantLock per client bucket.
 * Tokens are refilled periodically using a ScheduledExecutorService.
 *
 * <p>Usage example:
 * <pre>{@code
 * TokenBucket limiter = new TokenBucket(10, 2.0); // 10 tokens, 2/sec refill
 * limiter.allowRequest("client1"); // true or false
 * }</pre>
 */
public class TokenBucket implements RateLimiter {

    private final int capacity;
    private final double refillRate; // tokens per second
    private final Map<String, Bucket> buckets;
    private final ScheduledExecutorService scheduler;

    /**
     * Internal bucket state for a single client.
     */
    private static class Bucket {
        double tokens;
        final ReentrantLock lock = new ReentrantLock();

        Bucket(double initialTokens) {
            this.tokens = initialTokens;
        }
    }

    /**
     * Creates a TokenBucket rate limiter.
     *
     * @param capacity   maximum number of tokens per bucket
     * @param refillRate tokens added per second
     */
    public TokenBucket(int capacity, double refillRate) {
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.buckets = new ConcurrentHashMap<>();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "token-refill-thread");
            t.setDaemon(true);
            return t;
        });

        // Refill tokens every 100ms for smooth token accumulation
        scheduler.scheduleAtFixedRate(this::refillAll, 100, 100, TimeUnit.MILLISECONDS);
    }

    /**
     * Creates a TokenBucket without auto-refill (for testing).
     *
     * @param capacity   maximum number of tokens
     * @param refillRate tokens per second (not auto-refilled)
     * @param autoRefill whether to start auto-refill scheduler
     */
    public TokenBucket(int capacity, double refillRate, boolean autoRefill) {
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.buckets = new ConcurrentHashMap<>();
        if (autoRefill) {
            this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "token-refill-thread");
                t.setDaemon(true);
                return t;
            });
            scheduler.scheduleAtFixedRate(this::refillAll, 100, 100, TimeUnit.MILLISECONDS);
        } else {
            this.scheduler = null;
        }
    }

    /**
     * Manually refills tokens for all clients.
     */
    public void refillAll() {
        long now = System.nanoTime();
        for (Bucket bucket : buckets.values()) {
            refillBucket(bucket, now);
        }
    }

    private void refillBucket(Bucket bucket, long now) {
        bucket.lock.lock();
        try {
            if (bucket.tokens < capacity) {
                bucket.tokens = Math.min(capacity, bucket.tokens + refillRate * 0.1);
            }
        } finally {
            bucket.lock.unlock();
        }
    }

    @Override
    public boolean allowRequest(String clientId) {
        Bucket bucket = buckets.computeIfAbsent(clientId,
                k -> new Bucket(capacity));

        bucket.lock.lock();
        try {
            refillBucket(bucket, System.nanoTime());
            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return true;
            }
            return false;
        } finally {
            bucket.lock.unlock();
        }
    }

    /**
     * Returns the current token count for a client.
     *
     * @param clientId the client identifier
     * @return current available tokens
     */
    public double getTokens(String clientId) {
        Bucket bucket = buckets.get(clientId);
        if (bucket == null) return capacity;
        bucket.lock.lock();
        try {
            refillBucket(bucket, System.nanoTime());
            return bucket.tokens;
        } finally {
            bucket.lock.unlock();
        }
    }

    /**
     * Shuts down the refill scheduler.
     */
    public void shutdown() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    /**
     * Demo of the token bucket rate limiter.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Token Bucket Rate Limiter Demo ===\n");

        TokenBucket limiter = new TokenBucket(5, 2.0, false);

        String client = "user-1";
        System.out.println("Capacity: 5, Refill rate: 2 tokens/sec");
        System.out.println("Sending 8 requests rapidly:\n");

        for (int i = 1; i <= 8; i++) {
            boolean allowed = limiter.allowRequest(client);
            System.out.printf("  Request %d: %s (tokens remaining: %.1f)%n",
                    i, allowed ? "ALLOWED" : "REJECTED", limiter.getTokens(client));
        }

        System.out.println("\nRefilling tokens...");
        limiter.refillAll();
        limiter.refillAll();

        System.out.println("\nSending 3 more requests:");
        for (int i = 9; i <= 11; i++) {
            boolean allowed = limiter.allowRequest(client);
            System.out.printf("  Request %d: %s (tokens remaining: %.1f)%n",
                    i, allowed ? "ALLOWED" : "REJECTED", limiter.getTokens(client));
        }

        limiter.shutdown();
    }
}
