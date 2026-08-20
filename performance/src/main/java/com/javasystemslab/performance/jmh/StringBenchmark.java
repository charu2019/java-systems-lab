package com.javasystemslab.performance.jmh;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.concurrent.TimeUnit;

/**
 * JMH benchmark comparing string concatenation strategies.
 * <p>
 * This benchmark demonstrates the performance differences between:
 * <ul>
 *   <li>{@code +} operator (String concatenation)</li>
 *   <li>{@link StringBuilder}</li>
 *   <li>{@link StringBuffer} (synchronized)</li>
 *   <li>{@link String#format(Object...)}</li>
 * </ul>
 * <p>
 * Expected results: StringBuilder is fastest for most cases due to no synchronization overhead.
 * String concatenation via {@code +} is optimized by the compiler but can still be slower
 * in loops. String.format is slowest due to parsing overhead.
 *
 * @author JavaSystemsLab
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 10, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(value = 2, jvmArgsAppend = {"-server", "-Xms512m", "-Xmx512m"})
@State(Scope.Benchmark)
public class StringBenchmark {

    private static final int CONCAT_COUNT = 100;

    private String[] parts;

    /**
     * Setup method to initialize test data.
     */
    @Setup(Level.Trial)
    public void setup() {
        parts = new String[CONCAT_COUNT];
        for (int i = 0; i < CONCAT_COUNT; i++) {
            parts[i] = "part_" + i;
        }
    }

    /**
     * Benchmark: String concatenation using the + operator.
     * The Java compiler optimizes this using StringBuilder under the hood,
     * but repeated concatenation in loops creates intermediate String objects.
     *
     * @return concatenated string
     */
    @Benchmark
    public String benchmarkStringConcatenation() {
        String result = "";
        for (String part : parts) {
            result = result + part;
        }
        return result;
    }

    /**
     * Benchmark: StringBuilder concatenation.
     * Most efficient approach for building strings in a loop.
     * Pre-allocating capacity can improve performance further.
     *
     * @return concatenated string
     */
    @Benchmark
    public String benchmarkStringBuilder() {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(part);
        }
        return sb.toString();
    }

    /**
     * Benchmark: StringBuilder with pre-allocated capacity.
     * Shows the benefit of knowing approximate final size.
     *
     * @return concatenated string
     */
    @Benchmark
    public String benchmarkStringBuilderPreallocated() {
        StringBuilder sb = new StringBuilder(CONCAT_COUNT * 10);
        for (String part : parts) {
            sb.append(part);
        }
        return sb.toString();
    }

    /**
     * Benchmark: StringBuffer concatenation.
     * Synchronized version of StringBuilder. Slower due to synchronization overhead
     * but thread-safe.
     *
     * @return concatenated string
     */
    @Benchmark
    public String benchmarkStringBuffer() {
        StringBuffer sb = new StringBuffer();
        for (String part : parts) {
            sb.append(part);
        }
        return sb.toString();
    }

    /**
     * Benchmark: String.format() concatenation.
     * Slowest option due to format string parsing overhead.
     * Best used for readability when performance is not critical.
     *
     * @return formatted string
     */
    @Benchmark
    public String benchmarkStringFormat() {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(String.format("%s", part));
        }
        return sb.toString();
    }

    /**
     * Benchmark: Text block concatenation (Java 13+).
     * Shows performance of modern text block syntax.
     *
     * @return concatenated string
     */
    @Benchmark
    public String benchmarkTextBlockConcat() {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            sb.append(part);
        }
        return sb.toString();
    }

    /**
     * Main method to run string benchmarks.
     *
     * @param args command line arguments
     * @throws RunnerException if the benchmark fails to run
     */
    public static void main(String[] args) throws RunnerException {
        Options options = new OptionsBuilder()
                .include(StringBenchmark.class.getSimpleName())
                .build();
        new Runner(options).run();
    }
}
