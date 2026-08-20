package com.javasystemslab.performance.concurrency;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Java 21 Virtual Threads demonstration.
 * <p>
 * Virtual threads are lightweight threads that dramatically reduce the effort
 * of writing, maintaining, and observing high-throughput concurrent applications.
 * <p>
 * Key benefits:
 * <ul>
 *   <li>Millions of virtual threads can be created simultaneously</li>
 *   <li>Blocking a virtual thread releases its underlying platform thread</li>
 *   <li>I/O-bound applications see massive throughput improvements</li>
 *   <li>Structured concurrency simplifies thread lifecycle management</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
public class VirtualThreadDemo {

    private static final int TASK_COUNT = 10_000;
    private static final Duration IO_SIMULATION_DURATION = Duration.ofMillis(10);

    /**
     * Demonstrates the difference between platform threads and virtual threads
     * for I/O-bound tasks.
     */
    public void platformVsVirtual() {
        System.out.println("=== Platform Threads vs Virtual Threads ===\n");

        // Platform thread executor with fixed thread pool
        ExecutorService platformExecutor = Executors.newFixedThreadPool(200);

        // Virtual thread executor
        ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

        // Test with platform threads
        Instant platformStart = Instant.now();
        List<Future<Boolean>> platformFutures = new ArrayList<>();
        for (int i = 0; i < TASK_COUNT; i++) {
            platformFutures.add(platformExecutor.submit(() -> {
                simulateIO();
                return true;
            }));
        }
        for (Future<Boolean> future : platformFutures) {
            try {
                future.get();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        Duration platformDuration = Duration.between(platformStart, Instant.now());

        // Test with virtual threads
        Instant virtualStart = Instant.now();
        List<Future<Boolean>> virtualFutures = new ArrayList<>();
        for (int i = 0; i < TASK_COUNT; i++) {
            virtualFutures.add(virtualExecutor.submit(() -> {
                simulateIO();
                return true;
            }));
        }
        for (Future<Boolean> future : virtualFutures) {
            try {
                future.get();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        Duration virtualDuration = Duration.between(virtualStart, Instant.now());

        // Results
        System.out.printf("Task count: %,d%n", TASK_COUNT);
        System.out.printf("IO simulation: %d ms per task%n", IO_SIMULATION_DURATION.toMillis());
        System.out.println();
        System.out.printf("Platform threads (200 pool): %,d ms%n", platformDuration.toMillis());
        System.out.printf("Virtual threads (unbounded):  %,d ms%n", virtualDuration.toMillis());
        System.out.printf("Speedup: %.2fx%n",
                (double) platformDuration.toMillis() / virtualDuration.toMillis());

        platformExecutor.shutdown();
        virtualExecutor.shutdown();
    }

    /**
     * Demonstrates structured concurrency concepts.
     * <p>
     * Structured concurrency ensures that all tasks started in a scope
     * complete before the scope exits, making it easier to reason about
     * concurrent code.
     */
    public void structuredConcurrency() {
        System.out.println("\n=== Structured Concurrency Demo ===\n");

        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

        try {
            Instant start = Instant.now();

            // Start multiple concurrent tasks and wait for all
            List<Callable<String>> tasks = List.of(
                    () -> {
                        simulateIO();
                        return "Database query result";
                    },
                    () -> {
                        simulateIO();
                        return "API call result";
                    },
                    () -> {
                        simulateIO();
                        return "File read result";
                    }
            );

            List<Future<String>> futures = executor.invokeAll(tasks);

            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get());
            }

            Duration duration = Duration.between(start, Instant.now());
            System.out.println("Results:");
            results.forEach(r -> System.out.printf("  - %s%n", r));
            System.out.printf("Completed in %,d ms%n", duration.toMillis());

        } catch (InterruptedException | ExecutionException e) {
            Thread.currentThread().interrupt();
            e.printStackTrace();
        } finally {
            executor.shutdown();
        }
    }

    /**
     * Compares thread pool configurations for different workload types.
     */
    public void threadPoolComparison() {
        System.out.println("\n=== Thread Pool Comparison ===\n");

        int taskCount = 5_000;

        // Fixed thread pool (platform threads)
        ExecutorService fixedPool = Executors.newFixedThreadPool(200);

        // Virtual thread per task executor
        ExecutorService virtualPool = Executors.newVirtualThreadPerTaskExecutor();

        // Work-stealing pool (fork-join)
        ExecutorService forkJoinPool = Executors.newWorkStealingPool(200);

        // Test fixed thread pool
        Instant start1 = Instant.now();
        submitTasks(fixedPool, taskCount);
        Duration fixedDuration = Duration.between(start1, Instant.now());

        // Test virtual thread pool
        Instant start2 = Instant.now();
        submitTasks(virtualPool, taskCount);
        Duration virtualDuration = Duration.between(start2, Instant.now());

        // Test fork-join pool
        Instant start3 = Instant.now();
        submitTasks(forkJoinPool, taskCount);
        Duration forkJoinDuration = Duration.between(start3, Instant.now());

        System.out.printf("FixedThreadPool (200):  %,d ms%n", fixedDuration.toMillis());
        System.out.printf("VirtualThreadPerTask:   %,d ms%n", virtualDuration.toMillis());
        System.out.printf("WorkStealingPool (200): %,d ms%n", forkJoinDuration.toMillis());

        fixedPool.shutdown();
        virtualPool.shutdown();
        forkJoinPool.shutdown();
    }

    /**
     * Submits tasks to the given executor and waits for completion.
     */
    private void submitTasks(ExecutorService executor, int taskCount) {
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < taskCount; i++) {
            futures.add(executor.submit(() -> {
                simulateIO();
                return null;
            }));
        }
        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (InterruptedException | ExecutionException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Simulates an I/O-bound operation by sleeping.
     */
    private void simulateIO() {
        try {
            Thread.sleep(IO_SIMULATION_DURATION.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Main method to run all demonstrations.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        System.out.println("=== Java 21 Virtual Threads Demonstration ===\n");
        System.out.printf("Java version: %s%n%n", System.getProperty("java.version"));

        VirtualThreadDemo demo = new VirtualThreadDemo();

        demo.platformVsVirtual();
        demo.structuredConcurrency();
        demo.threadPoolComparison();

        System.out.println("\n=== Demo Complete ===");
    }
}
