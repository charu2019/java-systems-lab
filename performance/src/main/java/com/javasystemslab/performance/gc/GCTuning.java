package com.javasystemslab.performance.gc;

import java.lang.management.*;
import java.util.ArrayList;
import java.util.List;

/**
 * GC tuning demonstration showing different garbage collection algorithms
 * and their configuration.
 * <p>
 * This class demonstrates:
 * <ul>
 *   <li>Different GC algorithms: G1GC, ZGC, Shenandoah</li>
 *   <li>JVM flags for each algorithm</li>
 *   <li>Short-lived vs long-lived object creation patterns</li>
 *   <li>Memory usage monitoring via ManagementFactory</li>
 *   <li>GC monitoring and tuning</li>
 * </ul>
 *
 * <h3>JVM Flags Reference:</h3>
 * <ul>
 *   <li><b>G1GC:</b> {@code -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:G1HeapRegionSize=8m}</li>
 *   <li><b>ZGC:</b> {@code -XX:+UseZGC -XX:+ZGenerational}</li>
 *   <li><b>Shenandoah:</b> {@code -XX:+UseShenandoahGC -XX:ShenandoahGCHeuristics=compact}</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
public class GCTuning {

    private static final int SHORT_LIVED_OBJECTS = 100_000;
    private static final int LONG_LIVED_OBJECTS = 10_000;
    private static final int OBJECT_SIZE_BYTES = 1024;

    /**
     * JVM flags for G1GC (default in Java 9+).
     * Good general-purpose GC with predictable pause times.
     */
    public static final String G1GC_FLAGS =
            "-XX:+UseG1GC " +
            "-XX:MaxGCPauseMillis=200 " +
            "-XX:G1HeapRegionSize=8m " +
            "-XX:ParallelGCThreads=8 " +
            "-XX:ConcGCThreads=4 " +
            "-XX:InitiatingHeapOccupancyPercent=45";

    /**
     * JVM flags for ZGC (Java 15+ production ready).
     * Ultra-low latency GC with sub-millisecond pause times.
     */
    public static final String ZGC_FLAGS =
            "-XX:+UseZGC " +
            "-XX:+ZGenerational " +
            "-XX:SoftMaxHeapSize=2g " +
            "-XX:ConcGCThreads=4";

    /**
     * JVM flags for Shenandoah (OpenJDK only).
     * Low-pause GC that does most work concurrently.
     */
    public static final String SHENANDOAH_FLAGS =
            "-XX:+UseShenandoahGC " +
            "-XX:ShenandoahGCHeuristics=compact " +
            "-XX:ShenandoahMinFreeThreshold=10 " +
            "-XX:ConcGCThreads=4";

    private final List<Object> longLivedObjects = new ArrayList<>();
    private final MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
    private final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();

    /**
     * Creates many short-lived objects to trigger GC activity.
     * These objects are immediately eligible for collection after each iteration.
     *
     * @param iterations number of iterations to perform
     */
    public void createShortLivedObjects(int iterations) {
        for (int i = 0; i < iterations; i++) {
            // Allocate and discard objects immediately
            byte[] data = new byte[OBJECT_SIZE_BYTES];
            // Prevent JIT from optimizing away the allocation
            if (data[0] == 1) {
                throw new IllegalStateException("Should never happen");
            }
        }
    }

    /**
     * Creates long-lived objects that remain in memory.
     * These objects survive multiple GC cycles and are promoted to old generation.
     *
     * @param count number of long-lived objects to create
     */
    public void createLongLivedObjects(int count) {
        for (int i = 0; i < count; i++) {
            // Allocate objects that will be retained
            byte[] data = new byte[OBJECT_SIZE_BYTES];
            longLivedObjects.add(data);
        }
    }

    /**
     * Gets current memory usage statistics.
     *
     * @return formatted string with memory usage details
     */
    public String getMemoryUsage() {
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryBean.getNonHeapMemoryUsage();

        return String.format(
                "=== Memory Usage ===%n" +
                "Heap:%n" +
                "  Init:     %,d MB%n" +
                "  Used:     %,d MB%n" +
                "  Committed: %,d MB%n" +
                "  Max:      %,d MB%n" +
                "Non-Heap:%n" +
                "  Init:     %,d MB%n" +
                "  Used:     %,d MB%n" +
                "  Committed: %,d MB%n" +
                "  Max:      %,d MB",
                heapUsage.getInit() / (1024 * 1024),
                heapUsage.getUsed() / (1024 * 1024),
                heapUsage.getCommitted() / (1024 * 1024),
                heapUsage.getMax() / (1024 * 1024),
                nonHeapUsage.getInit() / (1024 * 1024),
                nonHeapUsage.getUsed() / (1024 * 1024),
                nonHeapUsage.getCommitted() / (1024 * 1024),
                nonHeapUsage.getMax() / (1024 * 1024)
        );
    }

    /**
     * Gets GC statistics from all registered garbage collectors.
     *
     * @return formatted string with GC statistics
     */
    public String getGCStatistics() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== GC Statistics ===\n");

        for (GarbageCollectorMXBean gcBean : gcBeans) {
            sb.append(String.format("Collector: %s%n", gcBean.getName()));
            sb.append(String.format("  Collection Count:  %,d%n", gcBean.getCollectionCount()));
            sb.append(String.format("  Collection Time:   %,d ms%n", gcBean.getCollectionTime()));

            String[] poolNames = gcBean.getMemoryPoolNames();
            if (poolNames != null) {
                for (int i = 0; i < poolNames.length; i++) {
                    sb.append(String.format("  Pool[%d]: %s%n", i, poolNames[i]));
                }
            }
        }

        return sb.toString();
    }

    /**
     * Performs GC and measures the pause time.
     *
     * @return pause time in milliseconds
     */
    public long performGCAndMeasurePause() {
        long beforeGc = 0;
        for (GarbageCollectorMXBean gcBean : gcBeans) {
            beforeGc += gcBean.getCollectionTime();
        }

        System.gc();

        try {
            Thread.sleep(100); // Give GC time to complete
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long afterGc = 0;
        for (GarbageCollectorMXBean gcBean : gcBeans) {
            afterGc += gcBean.getCollectionTime();
        }

        return afterGc - beforeGc;
    }

    /**
     * Simulates a workload that generates GC pressure.
     * Mix of short-lived and long-lived objects.
     *
     * @param durationMs how long to run the workload in milliseconds
     */
    public void simulateGCPressure(long durationMs) {
        long startTime = System.currentTimeMillis();
        int shortLivedCount = 0;
        int longLivedCount = 0;

        while (System.currentTimeMillis() - startTime < durationMs) {
            // Create short-lived objects (90% of allocations)
            for (int i = 0; i < 1000; i++) {
                byte[] data = new byte[OBJECT_SIZE_BYTES];
                shortLivedCount++;
            }

            // Occasionally create long-lived objects (10% of allocations)
            if (longLivedCount < LONG_LIVED_OBJECTS && shortLivedCount % 10 == 0) {
                byte[] data = new byte[OBJECT_SIZE_BYTES];
                longLivedObjects.add(data);
                longLivedCount++;
            }
        }

        System.out.printf("Workload complete: %,d short-lived, %,d long-lived objects%n",
                shortLivedCount, longLivedCount);
    }

    /**
     * Prints the current GC algorithm being used.
     */
    public static void printGCType() {
        List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
        System.out.println("=== Active GC Algorithm ===");
        for (GarbageCollectorMXBean gcBean : gcBeans) {
            System.out.printf("  %s%n", gcBean.getName());
        }
    }

    /**
     * Main method demonstrating GC tuning concepts.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        GCTuning gcTuning = new GCTuning();

        System.out.println("=== GC Tuning Demonstration ===\n");

        // Print current GC type
        printGCType();
        System.out.println();

        // Show JVM flags for different GC algorithms
        System.out.println("=== GC Algorithm JVM Flags ===");
        System.out.println("G1GC (default):");
        System.out.println("  " + G1GC_FLAGS.replace(" ", "\n  "));
        System.out.println("\nZGC:");
        System.out.println("  " + ZGC_FLAGS.replace(" ", "\n  "));
        System.out.println("\nShenandoah:");
        System.out.println("  " + SHENANDOAH_FLAGS.replace(" ", "\n  "));
        System.out.println();

        // Initial memory usage
        System.out.println(gcTuning.getMemoryUsage());
        System.out.println();

        // Create long-lived objects
        System.out.println("Creating long-lived objects...");
        gcTuning.createLongLivedObjects(LONG_LIVED_OBJECTS);
        System.out.println(gcTuning.getMemoryUsage());
        System.out.println();

        // Simulate GC pressure
        System.out.println("Simulating GC pressure for 2 seconds...");
        gcTuning.simulateGCPressure(2000);
        System.out.println();

        // Memory after workload
        System.out.println(gcTuning.getMemoryUsage());
        System.out.println();

        // GC statistics
        System.out.println(gcTuning.getGCStatistics());

        // Perform explicit GC and measure pause
        System.out.println("Performing explicit GC...");
        long pauseTime = gcTuning.performGCAndMeasurePause();
        System.out.printf("GC Pause Time: %d ms%n%n", pauseTime);

        // Final memory usage
        System.out.println(gcTuning.getMemoryUsage());

        // Create many short-lived objects to trigger GC
        System.out.println("\nCreating 100,000 short-lived objects...");
        gcTuning.createShortLivedObjects(SHORT_LIVED_OBJECTS);

        // Final GC statistics
        System.out.println(gcTuning.getGCStatistics());
    }
}
