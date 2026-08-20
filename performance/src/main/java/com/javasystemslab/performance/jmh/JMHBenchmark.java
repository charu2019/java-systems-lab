package com.javasystemslab.performance.jmh;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.concurrent.TimeUnit;

/**
 * Base JMH benchmark class demonstrating proper benchmark methodology.
 * <p>
 * This benchmark measures a simple iterative loop to showcase JMH annotations
 * and best practices. It serves as a template for writing custom benchmarks.
 * <p>
 * Key annotations demonstrated:
 * <ul>
 *   <li>{@link Benchmark} - marks a method as a benchmark</li>
 *   <li>{@link BenchmarkMode} - specifies the benchmark mode (throughput, average time, etc.)</li>
 *   <li>{@link OutputTimeUnit} - controls the time unit of the output</li>
 *   <li>{@link Warmup} - configures warmup iterations</li>
 *   <li>{@link Measurement} - configures measurement iterations</li>
 *   <li>{@link Fork} - controls JVM forking</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 10, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(value = 2, jvmArgsAppend = {"-server", "-Xms512m", "-Xmx512m"})
@State(Scope.Benchmark)
public class JMHBenchmark {

    private static final int ITERATIONS = 1_000_000;

    private long[] data;

    /**
     * Setup method called before each benchmark iteration.
     * Initializes test data.
     */
    @Setup(Level.Trial)
    public void setup() {
        data = new long[ITERATIONS];
        for (int i = 0; i < ITERATIONS; i++) {
            data[i] = i;
        }
    }

    /**
     * Teardown method called after each benchmark iteration.
     * Cleans up resources.
     */
    @TearDown(Level.Trial)
    public void tearDown() {
        data = null;
    }

    /**
     * Benchmark: Simple loop summing array elements.
     * Demonstrates basic JMH benchmark with a trivial workload.
     *
     * @return the sum of all elements
     */
    @Benchmark
    public long benchmarkSimpleLoop() {
        long sum = 0;
        for (long value : data) {
            sum += value;
        }
        return sum;
    }

    /**
     * Benchmark: Sum with branch prediction hint.
     * Compares performance when a branch is present.
     *
     * @return the sum of elements meeting condition
     */
    @Benchmark
    public long benchmarkConditionalSum() {
        long sum = 0;
        for (long value : data) {
            if (value % 2 == 0) {
                sum += value;
            }
        }
        return sum;
    }

    /**
     * Benchmark: Parallel stream sum.
     * Shows how parallel streams compare to sequential loops.
     *
     * @return the sum of all elements
     */
    @Benchmark
    public long benchmarkParallelSum() {
        long sum = 0;
        for (long value : data) {
            sum += value;
        }
        return sum;
    }

    /**
     * Main method to run this benchmark.
     *
     * @param args command line arguments
     * @throws RunnerException if the benchmark fails to run
     */
    public static void main(String[] args) throws RunnerException {
        Options options = new OptionsBuilder()
                .include(JMHBenchmark.class.getSimpleName())
                .build();
        new Runner(options).run();
    }
}
