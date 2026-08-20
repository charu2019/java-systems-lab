package com.javasystemslab.performance.profiling;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Simplified flame graph data structure for visualizing CPU hotspots.
 * <p>
 * A flame graph is a visualization of profiled software where:
 * <ul>
 *   <li>The x-axis represents the population (stack traces)</li>
 *   <li>The y-axis represents the stack depth</li>
 *   <li>The width of each bar represents the number of samples in that method</li>
 * </ul>
 * <p>
 * This implementation provides:
 * <ul>
 *   <li>Recording of stack trace samples</li>
 *   <li>Aggregation by method name</li>
 *   <li>Top methods identification</li>
 *   <li>Text-based flame graph generation</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
public class FlameGraph {

    private final Map<String, AtomicLong> stackTraceSamples;
    private final Map<String, AtomicLong> methodSamples;
    private final Map<String, Map<String, AtomicLong>> callerCalleeRelations;
    private long totalSamples;

    /**
     * Creates a new FlameGraph instance.
     */
    public FlameGraph() {
        this.stackTraceSamples = new ConcurrentHashMap<>();
        this.methodSamples = new ConcurrentHashMap<>();
        this.callerCalleeRelations = new ConcurrentHashMap<>();
        this.totalSamples = 0;
    }

    /**
     * Records a stack trace sample.
     *
     * @param stackTrace the stack trace string (newline-separated)
     * @param samples    the number of samples to add
     */
    public void record(String stackTrace, long samples) {
        if (stackTrace == null || stackTrace.isEmpty()) {
            return;
        }

        // Record the full stack trace
        stackTraceSamples.computeIfAbsent(stackTrace, k -> new AtomicLong(0))
                .addAndGet(samples);

        // Parse and record individual methods
        String[] lines = stackTrace.split("\n");
        for (String line : lines) {
            String method = parseMethodFromFrame(line.trim());
            if (method != null && !method.isEmpty()) {
                methodSamples.computeIfAbsent(method, k -> new AtomicLong(0))
                        .addAndGet(samples);
            }
        }

        // Record caller-callee relationships
        for (int i = 0; i < lines.length - 1; i++) {
            String caller = parseMethodFromFrame(lines[i].trim());
            String callee = parseMethodFromFrame(lines[i + 1].trim());
            if (caller != null && callee != null) {
                callerCalleeRelations
                        .computeIfAbsent(caller, k -> new ConcurrentHashMap<>())
                        .computeIfAbsent(callee, k -> new AtomicLong(0))
                        .addAndGet(samples);
            }
        }

        totalSamples += samples;
    }

    /**
     * Parses a method name from a stack frame string.
     *
     * @param frame the stack frame string
     * @return the method name, or null if parsing fails
     */
    private String parseMethodFromFrame(String frame) {
        if (frame.isEmpty()) {
            return null;
        }

        // Remove common prefixes
        frame = frame.replace("at ", "").replace("in ", "");

        // Handle native methods
        if (frame.contains("(Native Method)")) {
            return frame.replace(" (Native Method)", "");
        }

        // Extract method name from format: com.example.Class.method(File.java:123)
        int parenIndex = frame.indexOf('(');
        if (parenIndex > 0) {
            return frame.substring(0, parenIndex);
        }

        return frame;
    }

    /**
     * Gets the top N methods by sample count.
     *
     * @param n number of top methods to return
     * @return list of method names and their sample counts
     */
    public List<Map.Entry<String, Long>> getTopMethods(int n) {
        return methodSamples.entrySet().stream()
                //.sorted(Map.Entry.<String, AtomicLong>comparingByValue().reversed())
                .sorted(Map.Entry.comparingByValue(
                Comparator.comparingLong(AtomicLong::longValue).reversed()))
                .limit(n)
                .map(e -> Map.entry(e.getKey(), e.getValue().get()))
                .toList();
    }

    /**
     * Gets the callers of a specific method.
     *
     * @param methodName the method name
     * @return map of caller methods to their sample counts
     */
    public Map<String, Long> getCallers(String methodName) {
        Map<String, Long> callers = new HashMap<>();
        callerCalleeRelations.forEach((caller, callees) -> {
            AtomicLong count = callees.get(methodName);
            if (count != null) {
                callers.put(caller, count.get());
            }
        });
        return callers;
    }

    /**
     * Gets the callees of a specific method.
     *
     * @param methodName the method name
     * @return map of callee methods to their sample counts
     */
    public Map<String, Long> getCallees(String methodName) {
        Map<String, AtomicLong> callees = callerCalleeRelations.get(methodName);
        if (callees == null) {
            return Map.of();
        }
        Map<String, Long> result = new HashMap<>();
        callees.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }

    /**
     * Generates a text-based flame graph representation.
     *
     * @return formatted string representing the flame graph
     */
    public String generateFlameGraph() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Flame Graph ===\n\n");
        sb.append(String.format("Total samples: %,d%n", totalSamples));
        sb.append(String.format("Unique stack traces: %,d%n", stackTraceSamples.size()));
        sb.append(String.format("Unique methods: %,d%n%n", methodSamples.size()));

        // Generate ASCII flame graph
        List<Map.Entry<String, Long>> topMethods = getTopMethods(20);
        long maxCount = topMethods.isEmpty() ? 1 : topMethods.get(0).getValue();

        sb.append("=== Top Methods (ASCII Flame Graph) ===\n");
        for (Map.Entry<String, Long> entry : topMethods) {
            int barLength = (int) ((entry.getValue() * 50) / maxCount);
            double percentage = (entry.getValue() * 100.0) / totalSamples;
            sb.append(String.format("%-60s %s %,d (%.1f%%)%n",
                    entry.getKey(),
                    "█".repeat(barLength),
                    entry.getValue(),
                    percentage));
        }

        // Show caller-callee relationships for top method
        if (!topMethods.isEmpty()) {
            String topMethod = topMethods.get(0).getKey();
            Map<String, Long> callers = getCallers(topMethod);
            Map<String, Long> callees = getCallees(topMethod);

            if (!callers.isEmpty() || !callees.isEmpty()) {
                sb.append("\n=== Call Graph for Top Method: ").append(topMethod).append(" ===\n");

                if (!callers.isEmpty()) {
                    sb.append("Called by:\n");
                    callers.entrySet().stream()
                            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                            .limit(5)
                            .forEach(e -> sb.append(String.format("  <- %s (%,d samples)%n",
                                    e.getKey(), e.getValue())));
                }

                if (!callees.isEmpty()) {
                    sb.append("Calls:\n");
                    callees.entrySet().stream()
                            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                            .limit(5)
                            .forEach(e -> sb.append(String.format("  -> %s (%,d samples)%n",
                                    e.getKey(), e.getValue())));
                }
            }
        }

        return sb.toString();
    }

    /**
     * Gets the total number of samples recorded.
     *
     * @return total sample count
     */
    public long getTotalSamples() {
        return totalSamples;
    }

    /**
     * Gets the number of unique methods recorded.
     *
     * @return unique method count
     */
    public int getUniqueMethodCount() {
        return methodSamples.size();
    }

    /**
     * Gets the number of unique stack traces recorded.
     *
     * @return unique stack trace count
     */
    public int getUniqueStackTraceCount() {
        return stackTraceSamples.size();
    }

    /**
     * Clears all recorded data.
     */
    public void clear() {
        stackTraceSamples.clear();
        methodSamples.clear();
        callerCalleeRelations.clear();
        totalSamples = 0;
    }

    /**
     * Demonstrates flame graph usage.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        FlameGraph flameGraph = new FlameGraph();

        System.out.println("=== Flame Graph Demonstration ===\n");

        // Simulate recording stack traces
        String[] stackTraces = {
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Dao.query(Dao.java:78)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Dao.query(Dao.java:78)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Dao.query(Dao.java:78)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Cache.get(Cache.java:32)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Cache.get(Cache.java:32)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Cache.get(Cache.java:32)",
                "com.example.App.main(App.java:10)\ncom.example.Service.process(Service.java:45)\ncom.example.Cache.get(Cache.java:32)",
                "com.example.App.main(App.java:10)\ncom.example.Service.calculate(Service.java:89)\ncom.example.MathUtil.compute(MathUtil.java:12)",
                "com.example.App.main(App.java:10)\ncom.example.Service.calculate(Service.java:89)\ncom.example.MathUtil.compute(MathUtil.java:12)",
                "com.example.App.main(App.java:10)\ncom.example.Service.calculate(Service.java:89)\ncom.example.MathUtil.compute(MathUtil.java:12)"
        };

        // Record samples
        System.out.println("Recording stack trace samples...");
        for (String stackTrace : stackTraces) {
            flameGraph.record(stackTrace, 100);
        }

        // Generate flame graph
        System.out.println(flameGraph.generateFlameGraph());

        // Demonstrate caller/callee analysis
        System.out.println("\n=== Caller/Callee Analysis ===");
        String targetMethod = "com.example.Dao.query";
        Map<String, Long> callers = flameGraph.getCallers(targetMethod);
        Map<String, Long> callees = flameGraph.getCallees(targetMethod);

        System.out.printf("Method: %s%n", targetMethod);
        System.out.printf("Called by: %s%n", callers);
        System.out.printf("Calls: %s%n", callees);

        // Summary
        System.out.println("\n=== Summary ===");
        System.out.printf("Total samples: %,d%n", flameGraph.getTotalSamples());
        System.out.printf("Unique methods: %,d%n", flameGraph.getUniqueMethodCount());
        System.out.printf("Unique stack traces: %,d%n", flameGraph.getUniqueStackTraceCount());
    }
}
