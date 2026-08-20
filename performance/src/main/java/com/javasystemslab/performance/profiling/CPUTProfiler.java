package com.javasystemslab.performance.profiling;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * CPU profiling utility for tracking method execution times and call counts.
 * <p>
 * This profiler uses {@link ThreadMXBean} for CPU time tracking and provides:
 * <ul>
 *   <li>Method-level CPU time measurement</li>
 *   <li>Call count tracking</li>
 *   <li>Hot method identification</li>
 *   <li>Thread state analysis</li>
 * </ul>
 * <p>
 * Note: For accurate method-level profiling, consider using Java Flight Recorder
 * or async-profiler in production environments.
 *
 * @author JavaSystemsLab
 */
public class CPUTProfiler {

    private final ThreadMXBean threadMXBean;
    private final Map<String, AtomicLong> methodCallCounts;
    private final Map<String, AtomicLong> methodCpuTimes;
    private volatile boolean profiling = false;
    private long profilingStartTime;
    private final Map<Long, Long> threadCpuTimes = new ConcurrentHashMap<>();

    /**
     * Creates a new CPUTProfiler instance.
     */
    public CPUTProfiler() {
        this.threadMXBean = ManagementFactory.getThreadMXBean();
        this.methodCallCounts = new ConcurrentHashMap<>();
        this.methodCpuTimes = new ConcurrentHashMap<>();

        // Enable thread CPU time tracking if supported
        if (threadMXBean.isThreadCpuTimeSupported()) {
            threadMXBean.setThreadCpuTimeEnabled(true);
        }
    }

    /**
     * Starts CPU profiling.
     * Records the start time and initializes profiling state.
     */
    public void startProfiling() {
        profiling = true;
        profilingStartTime = System.nanoTime();
        methodCallCounts.clear();
        methodCpuTimes.clear();
        threadCpuTimes.clear();

        // Record initial CPU times for all threads
        long[] threadIds = threadMXBean.getAllThreadIds();
        for (long threadId : threadIds) {
            long cpuTime = threadMXBean.getThreadCpuTime(threadId);
            if (cpuTime != -1) {
                threadCpuTimes.put(threadId, cpuTime);
            }
        }
    }

    /**
     * Stops CPU profiling and returns the duration.
     *
     * @return profiling duration in nanoseconds
     */
    public long stopProfiling() {
        profiling = false;
        return System.nanoTime() - profilingStartTime;
    }

    /**
     * Records a method invocation with its CPU time.
     *
     * @param methodName the fully qualified method name
     * @param cpuTimeNanos CPU time consumed by the method in nanoseconds
     */
    public void recordMethod(String methodName, long cpuTimeNanos) {
        if (!profiling) {
            return;
        }
        methodCallCounts.computeIfAbsent(methodName, k -> new AtomicLong(0))
                .incrementAndGet();
        methodCpuTimes.computeIfAbsent(methodName, k -> new AtomicLong(0))
                .addAndGet(cpuTimeNanos);
    }

    /**
     * Records a method invocation (count only, no timing).
     *
     * @param methodName the fully qualified method name
     */
    public void recordMethodCall(String methodName) {
        if (!profiling) {
            return;
        }
        methodCallCounts.computeIfAbsent(methodName, k -> new AtomicLong(0))
                .incrementAndGet();
    }

    /**
     * Gets the top N hot methods by CPU time.
     *
     * @param n number of top methods to return
     * @return list of method names sorted by CPU time (descending)
     */
    public List<Map.Entry<String, Long>> getHotMethods(int n) {
        return methodCpuTimes.entrySet().stream()
            .map(entry -> Map.entry(entry.getKey(), entry.getValue().get()))
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(n)
            .toList();
    }

    /**
     * Gets method call counts.
     *
     * @return unmodifiable map of method names to call counts
     */
    public Map<String, Long> getMethodCallCounts() {
        Map<String, Long> counts = new HashMap<>();
        methodCallCounts.forEach((k, v) -> counts.put(k, v.get()));
        return Collections.unmodifiableMap(counts);
    }

    /**
     * Gets CPU times for each method.
     *
     * @return unmodifiable map of method names to CPU times in nanoseconds
     */
    public Map<String, Long> getMethodCpuTimes() {
        Map<String, Long> times = new HashMap<>();
        methodCpuTimes.forEach((k, v) -> times.put(k, v.get()));
        return Collections.unmodifiableMap(times);
    }

    /**
     * Gets the current thread's CPU time.
     *
     * @return CPU time in nanoseconds, or -1 if not supported
     */
    public long getCurrentThreadCpuTime() {
        return threadMXBean.getCurrentThreadCpuTime();
    }

    /**
     * Gets information about all live threads.
     *
     * @return list of thread info objects
     */
    public ThreadInfo[] getThreadInfo() {
        return threadMXBean.getThreadInfo(threadMXBean.getAllThreadIds());
    }

    /**
     * Gets thread dump information.
     *
     * @return formatted thread dump string
     */
    public String getThreadDump() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Thread Dump ===\n\n");

        ThreadInfo[] threadInfos = threadMXBean.dumpAllThreads(true, true);
        for (ThreadInfo info : threadInfos) {
            sb.append(String.format("\"%s\" #%d %s%n",
                    info.getThreadName(),
                    info.getThreadId(),
                    info.getThreadState()));

            StackTraceElement[] stackTrace = info.getStackTrace();
            for (StackTraceElement element : stackTrace) {
                sb.append(String.format("    at %s.%s(%s:%d)%n",
                        element.getClassName(),
                        element.getMethodName(),
                        element.getFileName(),
                        element.getLineNumber()));
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    /**
     * Checks if profiling is currently active.
     *
     * @return true if profiling is in progress
     */
    public boolean isProfiling() {
        return profiling;
    }

    /**
     * Generates a profiling report.
     *
     * @return formatted report string
     */
    public String generateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== CPU Profiling Report ===\n\n");

        sb.append(String.format("Profiling active: %s%n", profiling));
        if (!profiling && profilingStartTime > 0) {
            sb.append(String.format("Last profiling duration: %,d ms%n",
                    (System.nanoTime() - profilingStartTime) / 1_000_000));
        }

        sb.append("\n=== Top Methods by CPU Time ===\n");
        List<Map.Entry<String, Long>> hotMethods = getHotMethods(20);
        for (int i = 0; i < hotMethods.size(); i++) {
            Map.Entry<String, Long> entry = hotMethods.get(i);
            Long callCount = methodCallCounts.containsKey(entry.getKey())
                    ? methodCallCounts.get(entry.getKey()).get() : 0L;
            sb.append(String.format("%2d. %-50s CPU: %,d ms  Calls: %,d%n",
                    i + 1,
                    entry.getKey(),
                    entry.getValue() / 1_000_000,
                    callCount));
        }

        sb.append("\n=== Thread Information ===\n");
        sb.append(String.format("Live threads: %d%n", threadMXBean.getThreadCount()));
        sb.append(String.format("Peak threads: %d%n", threadMXBean.getPeakThreadCount()));
        sb.append(String.format("Daemon threads: %d%n", threadMXBean.getDaemonThreadCount()));

        return sb.toString();
    }

    /**
     * Demonstrates CPU profiler usage.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        CPUTProfiler profiler = new CPUTProfiler();

        System.out.println("=== CPU Profiler Demonstration ===\n");

        // Start profiling
        profiler.startProfiling();
        System.out.println("Profiling started...");

        // Simulate work
        for (int i = 0; i < 10; i++) {
            simulateComputation();
        }

        // Stop profiling
        long duration = profiler.stopProfiling();
        System.out.printf("Profiling stopped after %,d ms%n%n", duration / 1_000_000);

        // Generate report
        System.out.println(profiler.generateReport());

        // Demonstrate thread dump
        System.out.println("\n=== Thread Dump (first 5 threads) ===");
        ThreadInfo[] threadInfos = profiler.getThreadInfo();
        for (int i = 0; i < Math.min(5, threadInfos.length); i++) {
            ThreadInfo info = threadInfos[i];
            System.out.printf("\"%s\" %s%n", info.getThreadName(), info.getThreadState());
        }
    }

    /**
     * Simulates computation with some CPU work.
     */
    private static void simulateComputation() {
        long sum = 0;
        for (int i = 0; i < 1_000_000; i++) {
            sum += i;
        }
        // Prevent JIT from optimizing away
        if (sum < 0) {
            throw new RuntimeException("Should never happen");
        }
    }
}
