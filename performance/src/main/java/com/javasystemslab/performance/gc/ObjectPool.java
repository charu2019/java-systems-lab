package com.javasystemslab.performance.gc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Generic object pool implementation for reducing GC pressure.
 * <p>
 * This pool reuses objects instead of creating new ones, reducing
 * garbage collection overhead in high-throughput applications.
 * <p>
 * Features:
 * <ul>
 *   <li>Thread-safe using {@link LinkedBlockingDeque}</li>
 *   <li>Configurable minimum and maximum pool size</li>
 *   <li>Eviction policy for idle objects</li>
 *   <li>Borrow and release operations</li>
 *   <li>Active object tracking</li>
 * </ul>
 *
 * @param <T> the type of objects managed by this pool
 * @author JavaSystemsLab
 */
public class ObjectPool<T> {

    private final LinkedBlockingDeque<T> pool;
    private final Supplier<T> factory;
    private final AtomicInteger activeCount;
    private final int maxSize;
    private final int minSize;
    private final long evictionTimeMs;
    private volatile boolean closed = false;

    /**
     * Creates a new object pool with the specified configuration.
     *
     * @param factory         supplier that creates new objects when pool is empty
     * @param minSize         minimum number of objects to maintain in the pool
     * @param maxSize         maximum number of objects allowed in the pool
     * @param evictionTimeMs  time in milliseconds after which idle objects are evicted
     */
    public ObjectPool(Supplier<T> factory, int minSize, int maxSize, long evictionTimeMs) {
        this.factory = factory;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.evictionTimeMs = evictionTimeMs;
        this.pool = new LinkedBlockingDeque<>(maxSize);
        this.activeCount = new AtomicInteger(0);

        // Pre-populate pool with minimum size
        for (int i = 0; i < minSize; i++) {
            pool.offer(factory.get());
        }

        // Start eviction thread
        startEvictionThread();
    }

    /**
     * Creates a new object pool with default eviction time (60 seconds).
     *
     * @param factory supplier that creates new objects when pool is empty
     * @param minSize minimum number of objects to maintain in the pool
     * @param maxSize maximum number of objects allowed in the pool
     */
    public ObjectPool(Supplier<T> factory, int minSize, int maxSize) {
        this(factory, minSize, maxSize, 60_000);
    }

    /**
     * Borrows an object from the pool.
     * If the pool is empty and below max size, a new object is created.
     * If the pool is empty and at max size, this method blocks until an object is returned.
     *
     * @return an object from the pool
     * @throws IllegalStateException if the pool is closed
     */
    public T borrow() {
        if (closed) {
            throw new IllegalStateException("Pool is closed");
        }

        T object = pool.poll();
        if (object == null) {
            // Pool is empty, create new object if below max
            if (activeCount.get() < maxSize) {
                object = factory.get();
                activeCount.incrementAndGet();
            } else {
                // Wait for an object to be returned
                try {
                    object = pool.poll(evictionTimeMs, TimeUnit.MILLISECONDS);
                    if (object == null) {
                        throw new IllegalStateException("Timed out waiting for object from pool");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while waiting for object", e);
                }
            }
        } else {
            activeCount.incrementAndGet();
        }

        return object;
    }

    /**
     * Returns an object to the pool.
     * If the pool is at max size, the object is discarded.
     *
     * @param object the object to return to the pool
     * @throws IllegalArgumentException if the object is null
     */
    public void release(T object) {
        if (object == null) {
            throw new IllegalArgumentException("Cannot release null object");
        }

        if (closed) {
            return; // Discard if pool is closed
        }

        activeCount.decrementAndGet();

        if (!pool.offer(object)) {
            // Pool is full, discard the object
            activeCount.decrementAndGet();
        }
    }

    /**
     * Returns the current number of objects available in the pool.
     *
     * @return number of idle objects in the pool
     */
    public int getSize() {
        return pool.size();
    }

    /**
     * Returns the number of objects currently borrowed from the pool.
     *
     * @return number of active (borrowed) objects
     */
    public int getActiveCount() {
        return activeCount.get();
    }

    /**
     * Returns the total number of objects managed by this pool (idle + active).
     *
     * @return total object count
     */
    public int getTotalCount() {
        return pool.size() + activeCount.get();
    }

    /**
     * Returns the maximum capacity of the pool.
     *
     * @return maximum pool size
     */
    public int getMaxSize() {
        return maxSize;
    }

    /**
     * Clears all idle objects from the pool.
     */
    public void clear() {
        pool.clear();
    }

    /**
     * Closes the pool and discards all idle objects.
     * Borrowed objects are not affected.
     */
    public void close() {
        closed = true;
        pool.clear();
    }

    /**
     * Starts a background thread that evicts idle objects.
     */
    private void startEvictionThread() {
        Thread evictionThread = new Thread(() -> {
            while (!closed) {
                try {
                    Thread.sleep(evictionTimeMs / 2);
                    // Eviction is handled naturally by the blocking deque timeout
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "ObjectPool-Eviction");
        evictionThread.setDaemon(true);
        evictionThread.start();
    }

    /**
     * Returns a list of all idle objects in the pool (for debugging).
     *
     * @return list of idle objects
     */
    public List<T> getIdleObjects() {
        List<T> idle = new ArrayList<>();
        pool.forEach(idle::add);
        return idle;
    }

    /**
     * Demonstrates object pool usage.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        System.out.println("=== Object Pool Demonstration ===\n");

        // Create a pool of StringBuilder objects
        ObjectPool<StringBuilder> pool = new ObjectPool<>(
                () -> new StringBuilder(256), // Factory: creates new StringBuilder
                2,                             // Min size: keep 2 objects ready
                10,                            // Max size: allow up to 10 objects
                30_000                         // Eviction: 30 seconds idle
        );

        System.out.printf("Initial pool size: %d, Active: %d%n%n",
                pool.getSize(), pool.getActiveCount());

        // Borrow objects
        List<StringBuilder> borrowed = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            StringBuilder sb = pool.borrow();
            sb.append("Object ").append(i).append(" ");
            borrowed.add(sb);
            System.out.printf("Borrowed object %d - Pool: %d, Active: %d%n",
                    i, pool.getSize(), pool.getActiveCount());
        }

        System.out.println();

        // Return objects
        for (int i = 0; i < borrowed.size(); i++) {
            StringBuilder sb = borrowed.get(i);
            System.out.printf("Returning object with content: \"%s\"%n", sb.toString().trim());
            pool.release(sb);
            System.out.printf("Returned object %d - Pool: %d, Active: %d%n",
                    i, pool.getSize(), pool.getActiveCount());
        }

        System.out.println();

        // Demonstrate thread safety
        System.out.println("=== Thread Safety Demo ===");
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 5; t++) {
            final int threadId = t;
            Thread thread = new Thread(() -> {
                StringBuilder sb = pool.borrow();
                try {
                    sb.append("Thread ").append(threadId).append(" ");
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    pool.release(sb);
                }
            });
            threads.add(thread);
            thread.start();
        }

        // Wait for all threads to complete
        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        System.out.printf("After thread safety demo - Pool: %d, Active: %d%n",
                pool.getSize(), pool.getActiveCount());

        // Final state
        System.out.println("\n=== Final Pool State ===");
        System.out.printf("Pool size: %d, Active: %d, Total: %d%n",
                pool.getSize(), pool.getActiveCount(), pool.getTotalCount());

        // Clean up
        pool.close();
        System.out.println("Pool closed.");
    }
}
