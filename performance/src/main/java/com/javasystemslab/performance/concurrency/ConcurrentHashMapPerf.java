package com.javasystemslab.performance.concurrency;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Performance demonstration of ConcurrentHashMap vs synchronized HashMap.
 * <p>
 * This class demonstrates the performance benefits of ConcurrentHashMap
 * over Collections.synchronizedMap() for concurrent access patterns.
 * <p>
 * ConcurrentHashMap provides:
 * <ul>
 *   <li>Better concurrency through lock striping</li>
 *   <li>Atomic operations like computeIfAbsent, merge, reduce</li>
 *   <li>No null keys or values (by design for thread safety)</li>
 *   <li>Weakly consistent iterators (reflect state at some point in time)</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
public class ConcurrentHashMapPerf {

    private static final int INITIAL_CAPACITY = 100_000;
    private static final int THREAD_COUNT = 8;
    private static final int OPERATIONS_PER_THREAD = 500_000;

    private final ConcurrentHashMap<String, AtomicInteger> concurrentMap;
    private final Map<String, AtomicInteger> synchronizedMap;

    /**
     * Creates a new ConcurrentHashMapPerf instance.
     */
    public ConcurrentHashMapPerf() {
        this.concurrentMap = new ConcurrentHashMap<>(INITIAL_CAPACITY);
        this.synchronizedMap = Collections.synchronizedMap(new HashMap<>(INITIAL_CAPACITY));
    }

    /**
     * Demonstrates atomic operations on ConcurrentHashMap.
     */
    public void demonstrateAtomicOperations() {
        System.out.println("=== Atomic Operations Demo ===\n");

        // computeIfAbsent: Only compute if key is absent
        System.out.println("computeIfAbsent:");
        concurrentMap.clear();
        for (int i = 0; i < 10; i++) {
            String key = "key_" + (i % 5); // Only 5 unique keys
            concurrentMap.computeIfAbsent(key, k -> new AtomicInteger(0))
                    .incrementAndGet();
        }
        concurrentMap.forEach((k, v) ->
                System.out.printf("  %s: %d%n", k, v.get()));

        // merge: Combine values for existing keys
        System.out.println("\nmerge:");
        concurrentMap.clear();
        for (int i = 0; i < 10; i++) {
            String key = "key_" + (i % 3);
            concurrentMap.merge(key, new AtomicInteger(1), (existing, value) -> {
                existing.addAndGet(value.get());
                return existing;
            });
        }
        concurrentMap.forEach((k, v) ->
                System.out.printf("  %s: %d%n", k, v.get()));

        // reduce: Reduce all entries to a single value
        System.out.println("\nreduce (sum of all values):");
        int total = concurrentMap.reduceValuesToInt(
            1L, AtomicInteger::get, 0, Integer::sum);
        System.out.printf("  Total: %d%n", total);

        // compute: Update value atomically
        System.out.println("\ncompute (double each value):");
        concurrentMap.compute("key_0", (k, v) -> {
            if (v != null) {
                v.set(v.get() * 2);
            }
            return v;
        });
        System.out.printf("  key_0: %d%n", concurrentMap.get("key_0").get());
    }

    /**
     * Benchmarks ConcurrentHashMap vs synchronized HashMap for read operations.
     *
     * @return array containing [concurrentMapTime, synchronizedMapTime] in nanoseconds
     */
    public long[] benchmarkReadOperations() throws InterruptedException {
        // Pre-populate both maps
        for (int i = 0; i < INITIAL_CAPACITY; i++) {
            String key = "key_" + i;
            concurrentMap.put(key, new AtomicInteger(i));
            synchronizedMap.put(key, new AtomicInteger(i));
        }

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);

        // Benchmark ConcurrentHashMap
        long concurrentStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "key_" + (i % INITIAL_CAPACITY);
                    concurrentMap.get(key);
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long concurrentTime = System.nanoTime() - concurrentStart;

        // Benchmark synchronized HashMap
        executor = Executors.newFixedThreadPool(THREAD_COUNT);
        long synchronizedStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "key_" + (i % INITIAL_CAPACITY);
                    synchronizedMap.get(key);
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long synchronizedTime = System.nanoTime() - synchronizedStart;

        return new long[]{concurrentTime, synchronizedTime};
    }

    /**
     * Benchmarks ConcurrentHashMap vs synchronized HashMap for write operations.
     *
     * @return array containing [concurrentMapTime, synchronizedMapTime] in nanoseconds
     */
    public long[] benchmarkWriteOperations() throws InterruptedException {
        concurrentMap.clear();
        synchronizedMap.clear();

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);

        // Benchmark ConcurrentHashMap
        long concurrentStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            final int threadId = t;
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "thread_" + threadId + "_key_" + i;
                    concurrentMap.put(key, new AtomicInteger(i));
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long concurrentTime = System.nanoTime() - concurrentStart;

        // Benchmark synchronized HashMap
        executor = Executors.newFixedThreadPool(THREAD_COUNT);
        long synchronizedStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            final int threadId = t;
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "thread_" + threadId + "_key_" + i;
                    synchronizedMap.put(key, new AtomicInteger(i));
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long synchronizedTime = System.nanoTime() - synchronizedStart;

        return new long[]{concurrentTime, synchronizedTime};
    }

    /**
     * Benchmarks mixed read/write operations.
     *
     * @return array containing [concurrentMapTime, synchronizedMapTime] in nanoseconds
     */
    public long[] benchmarkMixedOperations() throws InterruptedException {
        concurrentMap.clear();
        synchronizedMap.clear();

        // Pre-populate with some data
        for (int i = 0; i < 10_000; i++) {
            concurrentMap.put("key_" + i, new AtomicInteger(i));
            synchronizedMap.put("key_" + i, new AtomicInteger(i));
        }

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);

        // Benchmark ConcurrentHashMap
        long concurrentStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            final int threadId = t;
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "key_" + (i % 10_000);
                    if (i % 10 == 0) {
                        // 10% writes
                        concurrentMap.put(key, new AtomicInteger(i));
                    } else {
                        // 90% reads
                        concurrentMap.get(key);
                    }
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long concurrentTime = System.nanoTime() - concurrentStart;

        // Benchmark synchronized HashMap
        executor = Executors.newFixedThreadPool(THREAD_COUNT);
        long synchronizedStart = System.nanoTime();
        for (int t = 0; t < THREAD_COUNT; t++) {
            final int threadId = t;
            executor.submit(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    String key = "key_" + (i % 10_000);
                    if (i % 10 == 0) {
                        synchronizedMap.put(key, new AtomicInteger(i));
                    } else {
                        synchronizedMap.get(key);
                    }
                }
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        long synchronizedTime = System.nanoTime() - synchronizedStart;

        return new long[]{concurrentTime, synchronizedTime};
    }

    /**
     * Main method to run performance demonstrations.
     *
     * @param args command line arguments
     * @throws InterruptedException if interrupted
     */
    public static void main(String[] args) throws InterruptedException {
        ConcurrentHashMapPerf perf = new ConcurrentHashMapPerf();

        System.out.println("=== ConcurrentHashMap Performance Demonstration ===\n");

        // Demonstrate atomic operations
        perf.demonstrateAtomicOperations();

        // Benchmark read operations
        System.out.println("\n=== Read Operations Benchmark ===");
        long[] readResults = perf.benchmarkReadOperations();
        double readSpeedup = (double) readResults[1] / readResults[0];
        System.out.printf("ConcurrentHashMap:    %,d ms%n", readResults[0] / 1_000_000);
        System.out.printf("Synchronized HashMap: %,d ms%n", readResults[1] / 1_000_000);
        System.out.printf("Speedup: %.2fx%n", readSpeedup);

        // Benchmark write operations
        System.out.println("\n=== Write Operations Benchmark ===");
        long[] writeResults = perf.benchmarkWriteOperations();
        double writeSpeedup = (double) writeResults[1] / writeResults[0];
        System.out.printf("ConcurrentHashMap:    %,d ms%n", writeResults[0] / 1_000_000);
        System.out.printf("Synchronized HashMap: %,d ms%n", writeResults[1] / 1_000_000);
        System.out.printf("Speedup: %.2fx%n", writeSpeedup);

        // Benchmark mixed operations
        System.out.println("\n=== Mixed Operations Benchmark ===");
        long[] mixedResults = perf.benchmarkMixedOperations();
        double mixedSpeedup = (double) mixedResults[1] / mixedResults[0];
        System.out.printf("ConcurrentHashMap:    %,d ms%n", mixedResults[0] / 1_000_000);
        System.out.printf("Synchronized HashMap: %,d ms%n", mixedResults[1] / 1_000_000);
        System.out.printf("Speedup: %.2fx%n", mixedSpeedup);

        System.out.println("\n=== Summary ===");
        System.out.printf("Read operations:    %.2fx faster%n", readSpeedup);
        System.out.printf("Write operations:   %.2fx faster%n", writeSpeedup);
        System.out.printf("Mixed operations:   %.2fx faster%n", mixedSpeedup);
    }
}
