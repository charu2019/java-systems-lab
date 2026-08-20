package com.javasystemslab.performance.profiling;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Memory profiling utility for tracking object sizes and memory usage.
 * <p>
 * This profiler provides methods to:
 * <ul>
 *   <li>Estimate object sizes using shallow size approximation</li>
 *   <li>Track memory usage over time</li>
 *   <li>Monitor specific objects for memory leaks</li>
 *   <li>Generate memory usage reports</li>
 * </ul>
 * <p>
 * Note: This implementation uses reflection to simulate {@code java.lang.instrument.Instrumentation}
 * capabilities. For production use, consider using a proper Java agent with the Instrumentation API.
 *
 * @author JavaSystemsLab
 */
public class MemoryProfiler {

    private final MemoryMXBean memoryBean;
    private final Map<String, AtomicLong> trackedObjects;
    private final Map<String, Long> objectSizes;
    private final long startTime;

    /**
     * Creates a new MemoryProfiler instance.
     */
    public MemoryProfiler() {
        this.memoryBean = ManagementFactory.getMemoryMXBean();
        this.trackedObjects = new ConcurrentHashMap<>();
        this.objectSizes = new ConcurrentHashMap<>();
        this.startTime = System.currentTimeMillis();
    }

    /**
     * Estimates the shallow size of an object in bytes.
     * <p>
     * This is an approximation based on field types and alignment rules.
     * Actual size may vary depending on JVM implementation and padding.
     *
     * @param object the object to measure
     * @return estimated size in bytes
     */
    public long getObjectSize(Object object) {
        if (object == null) {
            return 0;
        }

        long size = 16; // Object header (12 bytes + 4 bytes padding on 64-bit JVM)

        Class<?> clazz = object.getClass();

        if (object instanceof String s) {
            size += 40; // String overhead
            size += s.length() * 2L; // char array (compressed)
        } else if (object instanceof byte[] bytes) {
            size += 16; // array header
            size += bytes.length;
        } else if (object instanceof int[] ints) {
            size += 16;
            size += ints.length * 4L;
        } else if (object instanceof long[] longs) {
            size += 16;
            size += longs.length * 8L;
        } else if (object instanceof Object[] objects) {
            size += 16;
            size += objects.length * 8L; // references
        } else {
            // Estimate based on fields
            Field[] fields = clazz.getDeclaredFields();
            for (Field field : fields) {
                Class<?> type = field.getType();
                if (type == long.class || type == double.class) {
                    size += 8;
                } else if (type == int.class || type == float.class) {
                    size += 4;
                } else if (type == short.class || type == char.class) {
                    size += 2;
                } else if (type == byte.class || type == boolean.class) {
                    size += 1;
                } else {
                    size += 8; // reference
                }
            }
        }

        // Align to 8 bytes
        return (size + 7) & ~7;
    }

    /**
     * Gets current memory usage statistics.
     *
     * @return formatted string with memory usage details
     */
    public String getMemoryUsage() {
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryBean.getNonHeapMemoryUsage();

        long heapUsed = heapUsage.getUsed();
        long heapMax = heapUsage.getMax();
        long heapUsedPercent = heapMax > 0 ? (heapUsed * 100) / heapMax : 0;

        return String.format(
                "=== Memory Usage Report ===%n" +
                "Timestamp: %,d ms since start%n" +
                "Heap:%n" +
                "  Used:     %,d MB (%,d%% of max)%n" +
                "  Committed: %,d MB%n" +
                "  Max:      %,d MB%n" +
                "Non-Heap:%n" +
                "  Used:     %,d MB%n" +
                "  Committed: %,d MB%n" +
                "Total tracked objects: %d%n" +
                "Total tracked memory: %,d bytes",
                System.currentTimeMillis() - startTime,
                heapUsed / (1024 * 1024),
                heapUsedPercent,
                heapUsage.getCommitted() / (1024 * 1024),
                heapMax / (1024 * 1024),
                nonHeapUsage.getUsed() / (1024 * 1024),
                nonHeapUsage.getCommitted() / (1024 * 1024),
                trackedObjects.size(),
                objectSizes.values().stream().mapToLong(Long::longValue).sum()
        );
    }

    /**
     * Starts tracking an object for memory monitoring.
     *
     * @param object the object to track
     * @param name   a descriptive name for the tracked object
     */
    public void trackObject(Object object, String name) {
        if (object == null) {
            throw new IllegalArgumentException("Cannot track null object");
        }
        long size = getObjectSize(object);
        trackedObjects.computeIfAbsent(name, k -> new AtomicLong(size));
        objectSizes.put(name, size);
    }

    /**
     * Updates the tracked size of an object.
     *
     * @param name   the name of the tracked object
     * @param object the current object reference
     */
    public void updateTrackedObject(String name, Object object) {
        if (object == null) {
            trackedObjects.remove(name);
            objectSizes.remove(name);
            return;
        }
        long newSize = getObjectSize(object);
        trackedObjects.computeIfPresent(name, (k, v) -> {
            v.set(newSize);
            return v;
        });
        objectSizes.put(name, newSize);
    }

    /**
     * Gets all tracked objects and their sizes.
     *
     * @return map of object names to their sizes in bytes
     */
    public Map<String, Long> getTrackedObjects() {
        return Map.copyOf(objectSizes);
    }

    /**
     * Generates a comprehensive memory profiling report.
     *
     * @return formatted report string
     */
    public String generateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Memory Profiling Report ===\n\n");

        sb.append(getMemoryUsage());
        sb.append("\n\n");

        sb.append("=== Tracked Objects ===\n");
        if (objectSizes.isEmpty()) {
            sb.append("No objects currently tracked.\n");
        } else {
            objectSizes.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .forEach(entry -> sb.append(String.format("  %-30s %,d bytes%n",
                            entry.getKey(), entry.getValue())));
        }

        sb.append("\n=== JVM Memory Pools ===\n");
        for (var pool : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage usage = pool.getUsage();
            sb.append(String.format("  %-30s Used: %,d MB, Max: %,d MB%n",
                    pool.getName(),
                    usage.getUsed() / (1024 * 1024),
                    usage.getMax() / (1024 * 1024)));
        }

        return sb.toString();
    }

    /**
     * Demonstrates memory profiler usage.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        MemoryProfiler profiler = new MemoryProfiler();

        System.out.println("=== Memory Profiler Demonstration ===\n");

        // Track various objects
        String largeString = "A".repeat(10_000);
        profiler.trackObject(largeString, "Large String");

        int[] largeArray = new int[10_000];
        profiler.trackObject(largeArray, "Large Int Array");

        byte[] largeByteArray = new byte[10_000];
        profiler.trackObject(largeByteArray, "Large Byte Array");

        List<String> arrayList = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            arrayList.add("Element " + i);
        }
        profiler.trackObject(arrayList, "ArrayList with 1000 elements");

        // Print initial report
        System.out.println(profiler.generateReport());

        // Simulate memory growth
        System.out.println("\n=== Simulating Memory Growth ===");
        List<byte[]> memoryGrowth = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            memoryGrowth.add(new byte[100_000]);
            if (i % 20 == 0) {
                System.out.printf("Allocated %d MB%n",
                        (i + 1) * 100_000 / (1024 * 1024));
            }
        }

        // Update tracked objects
        profiler.updateTrackedObject("Large String", largeString);

        // Final report
        System.out.println("\n" + profiler.generateReport());

        // Get individual object sizes
        System.out.println("\n=== Individual Object Sizes ===");
        System.out.printf("Large String: %,d bytes%n", profiler.getObjectSize(largeString));
        System.out.printf("Large Int Array: %,d bytes%n", profiler.getObjectSize(largeArray));
        System.out.printf("Large Byte Array: %,d bytes%n", profiler.getObjectSize(largeByteArray));
        System.out.printf("ArrayList: %,d bytes%n", profiler.getObjectSize(arrayList));
    }
}
