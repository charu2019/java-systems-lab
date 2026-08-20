package com.javasystemslab.performance.gc;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Cache implementation using WeakReference and SoftReference for automatic memory management.
 * <p>
 * This cache uses {@link WeakHashMap} for key storage and {@link SoftReference} for values,
 * allowing the garbage collector to automatically reclaim cache entries when memory is low.
 * <p>
 * Key characteristics:
 * <ul>
 *   <li>Keys are held using weak references - they can be GC'd if no other strong references exist</li>
 *   <li>Values are held using soft references - they are GC'd only before an OutOfMemoryError</li>
 *   <li>Cache size is not fixed - it adapts based on memory pressure</li>
 *   <li>Thread-safe operations using ConcurrentHashMap for metadata</li>
 * </ul>
 *
 * @param <K> the type of keys maintained by this cache
 * @param <V> the type of mapped values
 * @author JavaSystemsLab
 */
public class WeakReferenceCache<K, V> {

    private final WeakHashMap<K, SoftReference<V>> cache;
    private final ConcurrentHashMap<K, Long> accessTimes;
    private final ReferenceQueue<V> referenceQueue;
    private final ScheduledExecutorService cleanupExecutor;
    private volatile int hitCount = 0;
    private volatile int missCount = 0;

    /**
     * Creates a new WeakReferenceCache with automatic cleanup.
     */
    public WeakReferenceCache() {
        this.cache = new WeakHashMap<>();
        this.accessTimes = new ConcurrentHashMap<>();
        this.referenceQueue = new ReferenceQueue<>();
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "WeakRefCache-Cleanup");
            t.setDaemon(true);
            return t;
        });

        // Schedule periodic cleanup of stale references
        cleanupExecutor.scheduleAtFixedRate(
                this::cleanupStaleReferences, 5, 5, TimeUnit.SECONDS);
    }

    /**
     * Stores a key-value pair in the cache.
     *
     * @param key   the key (held as weak reference)
     * @param value the value (held as soft reference)
     */
    public synchronized void put(K key, V value) {
        cache.put(key, new SoftReference<>(value, referenceQueue));
        accessTimes.put(key, System.currentTimeMillis());
    }

    /**
     * Retrieves a value from the cache by key.
     *
     * @param key the key to look up
     * @return the value if present and not GC'd, or null
     */
    public synchronized V get(K key) {
        SoftReference<V> ref = cache.get(key);
        if (ref != null) {
            V value = ref.get();
            if (value != null) {
                hitCount++;
                accessTimes.put(key, System.currentTimeMillis());
                return value;
            } else {
                // Value was GC'd, remove stale entry
                cache.remove(key);
                accessTimes.remove(key);
            }
        }
        missCount++;
        return null;
    }

    /**
     * Removes an entry from the cache.
     *
     * @param key the key to remove
     * @return true if the entry existed and was removed
     */
    public synchronized boolean remove(K key) {
        accessTimes.remove(key);
        return cache.remove(key) != null;
    }

    /**
     * Returns the number of entries currently in the cache.
     * Note: Some entries may have been GC'd and not yet cleaned up.
     *
     * @return approximate number of entries
     */
    public synchronized int size() {
        // Clean up stale entries first
        cleanupStaleReferences();
        return cache.size();
    }

    /**
     * Returns the number of cache hits.
     *
     * @return hit count
     */
    public int getHitCount() {
        return hitCount;
    }

    /**
     * Returns the number of cache misses.
     *
     * @return miss count
     */
    public int getMissCount() {
        return missCount;
    }

    /**
     * Returns the cache hit ratio.
     *
     * @return hit ratio between 0.0 and 1.0
     */
    public double getHitRatio() {
        int total = hitCount + missCount;
        return total == 0 ? 0.0 : (double) hitCount / total;
    }

    /**
     * Returns all keys currently in the cache.
     *
     * @return list of keys
     */
    public synchronized List<K> keySet() {
        return new ArrayList<>(cache.keySet());
    }

    /**
     * Clears all entries from the cache.
     */
    public synchronized void clear() {
        cache.clear();
        accessTimes.clear();
    }

    /**
     * Removes stale references from the cache.
     */
    private void cleanupStaleReferences() {
        java.lang.ref.Reference<? extends V> ref;
        while ((ref = referenceQueue.poll()) != null) {
            // Find and remove the corresponding entry
            final java.lang.ref.Reference<? extends V> staleReference = ref;
            synchronized (this) {
                cache.entrySet().removeIf(entry ->
                        entry.getValue() == staleReference);
            }
        }
    }

    /**
     * Shuts down the cleanup executor.
     */
    public void shutdown() {
        cleanupExecutor.shutdown();
        try {
            if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                cleanupExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            cleanupExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Demonstrates WeakReferenceCache behavior with GC.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        System.out.println("=== WeakReferenceCache Demonstration ===\n");

        WeakReferenceCache<String, byte[]> cache = new WeakReferenceCache<>();

        // Populate cache
        System.out.println("Populating cache with 1000 entries...");
        for (int i = 0; i < 1000; i++) {
            String key = "key_" + i;
            byte[] value = new byte[1024]; // 1KB values
            cache.put(key, value);
        }

        System.out.printf("Cache size: %d%n", cache.size());
        System.out.printf("Memory used: %,d MB%n",
                (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024));

        // Access some entries
        System.out.println("\nAccessing first 100 entries...");
        for (int i = 0; i < 100; i++) {
            byte[] value = cache.get("key_" + i);
            if (value != null) {
                value[0] = (byte) i; // Access the value
            }
        }

        System.out.printf("Hit ratio: %.2f%%%n", cache.getHitRatio() * 100);

        // Try to allocate more memory to trigger GC
        System.out.println("\nAttempting to trigger GC by allocating memory...");
        List<byte[]> tempAllocation = new ArrayList<>();
        try {
            for (int i = 0; i < 100; i++) {
                tempAllocation.add(new byte[1024 * 1024]); // 1MB chunks
            }
        } catch (OutOfMemoryError e) {
            System.out.println("OutOfMemoryError caught - GC reclaimed memory");
        }

        // Force GC
        System.out.println("Forcing garbage collection...");
        System.gc();
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Check cache size after GC
        System.out.printf("Cache size after GC: %d%n", cache.size());
        System.out.printf("Cache hits: %d, Misses: %d%n",
                cache.getHitCount(), cache.getMissCount());

        // Show remaining keys
        List<String> remainingKeys = cache.keySet();
        System.out.printf("Remaining keys: %d%n", remainingKeys.size());
        if (!remainingKeys.isEmpty()) {
            System.out.printf("First 10 remaining keys: %s%n",
                    remainingKeys.subList(0, Math.min(10, remainingKeys.size())));
        }

        // Demonstrate thread safety
        System.out.println("\n=== Thread Safety Demo ===");
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 5; t++) {
            final int threadId = t;
            Thread thread = new Thread(() -> {
                for (int i = 0; i < 100; i++) {
                    String key = "thread_" + threadId + "_" + i;
                    cache.put(key, new byte[512]);
                    cache.get(key);
                }
            });
            threads.add(thread);
            thread.start();
        }

        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        System.out.printf("After thread safety demo - Cache size: %d%n", cache.size());

        // Clean shutdown
        cache.shutdown();
        System.out.println("Cache shutdown complete.");
    }
}
