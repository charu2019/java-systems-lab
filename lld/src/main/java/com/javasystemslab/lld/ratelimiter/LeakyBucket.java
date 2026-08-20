package com.javasystemslab.lld.ratelimiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Leaky bucket rate limiter.
 * Requests are added to a bucket and processed at a fixed outflow rate.
 * When the bucket is full, new requests are rejected.
 *
 * <p>This provides smooth, constant-rate processing regardless of input burstiness.
 *
 * <p>Usage example:
 * <pre>{@code
 * LeakyBucket limiter = new LeakyBucket(10, 2.0); // capacity 10, drains 2/sec
 * limiter.allowRequest("client1");
 * }</pre>
 */
public class LeakyBucket implements RateLimiter {

    private final int capacity;
    private final double leakRate; // requests per second
    private final Map<String, BucketState> buckets;
    private final ScheduledExecutorService scheduler;

    /**
     * Internal state for a client's bucket.
     */
    private static class BucketState {
        final AtomicInteger waterLevel;
        final ReentrantLock lock = new ReentrantLock();
        volatile long lastLeakTime;

        BucketState(int initialLevel) {
            this.waterLevel = new AtomicInteger(initialLevel);
            this.lastLeakTime = System.nanoTime();
        }
    }

    /**
     * Creates a LeakyBucket rate limiter.
     *
     * @param capacity  maximum bucket size (burst capacity)
     * @param leakRate  requests leaked per second
     */
    public LeakyBucket(int capacity, double leakRate) {
        this.capacity = capacity;
        this.leakRate = leakRate;
        this.buckets = new ConcurrentHashMap<>();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "leaky-bucket-thread");
            t.setDaemon(true);
            return t;
        });

        // Leak water every 100ms
        scheduler.scheduleAtFixedRate(this::leakAll, 100, 100, TimeUnit.MILLISECONDS);
    }

    /**
     * Leaks water from all buckets.
     */
    private void leakAll() {
        long now = System.nanoTime();
        for (BucketState state : buckets.values()) {
            leakBucket(state, now);
        }
    }

    private void leakBucket(BucketState state, long now) {
        state.lock.lock();
        try {
            double elapsed = (now - state.lastLeakTime) / 1_000_000_000.0;
            int leaked = (int) (elapsed * leakRate);
            if (leaked > 0) {
                int current = state.waterLevel.get();
                state.waterLevel.set(Math.max(0, current - leaked));
                state.lastLeakTime = now;
            }
        } finally {
            state.lock.unlock();
        }
    }

    @Override
    public boolean allowRequest(String clientId) {
        BucketState state = buckets.computeIfAbsent(clientId,
                k -> new BucketState(0));

        state.lock.lock();
        try {
            leakBucket(state, System.nanoTime());

            if (state.waterLevel.get() < capacity) {
                state.waterLevel.incrementAndGet();
                return true;
            }
            return false;
        } finally {
            state.lock.unlock();
        }
    }

    /**
     * Returns the current water level for a client's bucket.
     *
     * @param clientId the client identifier
     * @return current water level (0 = empty, capacity = full)
     */
    public int getWaterLevel(String clientId) {
        BucketState state = buckets.get(clientId);
        if (state == null) return 0;
        leakBucket(state, System.nanoTime());
        return state.waterLevel.get();
    }

    /**
     * Returns the remaining capacity for a client.
     *
     * @param clientId the client identifier
     * @return remaining capacity
     */
    public int getRemainingCapacity(String clientId) {
        return Math.max(0, capacity - getWaterLevel(clientId));
    }

    /**
     * Resets the bucket for a client.
     *
     * @param clientId the client to reset
     */
    public void reset(String clientId) {
        buckets.remove(clientId);
    }

    /**
     * Shuts down the leak scheduler.
     */
    public void shutdown() {
        scheduler.shutdownNow();
    }

    /**
     * Demo comparing all three rate limiters.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("========================================================");
        System.out.println("       RATE LIMITER COMPARISON DEMO");
        System.out.println("========================================================\n");

        // Token Bucket: 5 capacity, 2 tokens/sec refill
        System.out.println("--- Token Bucket (capacity=5, refill=2/sec) ---");
        TokenBucket tokenBucket = new TokenBucket(5, 2.0, false);
        String client1 = "client-A";

        for (int i = 1; i <= 8; i++) {
            boolean allowed = tokenBucket.allowRequest(client1);
            System.out.printf("  Request %d: %s (tokens: %.1f)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    tokenBucket.getTokens(client1));
        }
        tokenBucket.shutdown();

        // Sliding Window: 5 requests per 5 seconds
        System.out.println("\n--- Sliding Window (5 req/5 sec) ---");
        SlidingWindow slidingWindow = new SlidingWindow(5, 5);
        String client2 = "client-B";

        for (int i = 1; i <= 8; i++) {
            boolean allowed = slidingWindow.allowRequest(client2);
            System.out.printf("  Request %d: %s (in window: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    slidingWindow.getCurrentCount(client2),
                    slidingWindow.getRemainingRequests(client2));
        }

        // Leaky Bucket: capacity 5, leak rate 2/sec
        System.out.println("\n--- Leaky Bucket (capacity=5, leak=2/sec) ---");
        LeakyBucket leakyBucket = new LeakyBucket(5, 2.0);
        String client3 = "client-C";

        for (int i = 1; i <= 8; i++) {
            boolean allowed = leakyBucket.allowRequest(client3);
            System.out.printf("  Request %d: %s (water level: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    leakyBucket.getWaterLevel(client3),
                    leakyBucket.getRemainingCapacity(client3));
        }

        System.out.println("\nWaiting 2 seconds for leak...");
        Thread.sleep(2000);

        System.out.println("\nAfter waiting:");
        for (int i = 9; i <= 11; i++) {
            boolean allowed = leakyBucket.allowRequest(client3);
            System.out.printf("  Request %d: %s (water level: %d, remaining: %d)%n",
                    i, allowed ? "ALLOWED" : "REJECTED",
                    leakyBucket.getWaterLevel(client3),
                    leakyBucket.getRemainingCapacity(client3));
        }

        leakyBucket.shutdown();
    }
}
