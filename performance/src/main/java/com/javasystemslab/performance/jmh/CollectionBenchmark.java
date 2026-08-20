package com.javasystemslab.performance.jmh;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * JMH benchmark comparing collection performance characteristics.
 * <p>
 * This benchmark demonstrates the performance differences between:
 * <ul>
 *   <li>{@link ArrayList} vs {@link LinkedList} for random and sequential access</li>
 *   <li>{@link HashMap} vs {@link TreeMap} for get operations</li>
 *   <li>{@link HashSet} vs {@link TreeSet} for contains operations</li>
 * </ul>
 * <p>
 * Expected results:
 * <ul>
 *   <li>ArrayList outperforms LinkedList for random access due to cache locality</li>
 *   <li>LinkedList may outperform ArrayList for sequential insertion at ends</li>
 *   <li>HashMap outperforms TreeMap for get operations (O(1) vs O(log n))</li>
 *   <li>HashSet outperforms TreeSet for contains operations</li>
 * </ul>
 *
 * @author JavaSystemsLab
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 10, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(value = 2, jvmArgsAppend = {"-server", "-Xms512m", "-Xmx512m"})
@State(Scope.Benchmark)
public class CollectionBenchmark {

    private static final int SIZE = 10_000;
    private static final int LOOKUPS = 1_000;

    private ArrayList<Integer> arrayList;
    private LinkedList<Integer> linkedList;
    private HashMap<Integer, Integer> hashMap;
    private TreeMap<Integer, Integer> treeMap;
    private HashSet<Integer> hashSet;
    private TreeSet<Integer> treeSet;
    private int[] randomIndices;
    private Integer[] lookupKeys;

    /**
     * Setup method to initialize all collections with test data.
     */
    @Setup(Level.Trial)
    public void setup() {
        Random random = new Random(42);

        // Initialize ArrayList
        arrayList = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            arrayList.add(i);
        }

        // Initialize LinkedList
        linkedList = new LinkedList<>();
        for (int i = 0; i < SIZE; i++) {
            linkedList.add(i);
        }

        // Initialize HashMap
        hashMap = new HashMap<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            hashMap.put(i, i);
        }

        // Initialize TreeMap
        treeMap = new TreeMap<>();
        for (int i = 0; i < SIZE; i++) {
            treeMap.put(i, i);
        }

        // Initialize HashSet
        hashSet = new HashSet<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            hashSet.add(i);
        }

        // Initialize TreeSet
        treeSet = new TreeSet<>();
        for (int i = 0; i < SIZE; i++) {
            treeSet.add(i);
        }

        // Generate random indices for lookups
        randomIndices = new int[LOOKUPS];
        for (int i = 0; i < LOOKUPS; i++) {
            randomIndices[i] = random.nextInt(SIZE);
        }

        // Generate lookup keys for map/set operations
        lookupKeys = new Integer[LOOKUPS];
        for (int i = 0; i < LOOKUPS; i++) {
            lookupKeys[i] = random.nextInt(SIZE);
        }
    }

    /**
     * Benchmark: ArrayList random access using get(index).
     *
     * @return the accessed value
     */
    @Benchmark
    public int benchmarkArrayListRandomAccess() {
        int sum = 0;
        for (int idx : randomIndices) {
            sum += arrayList.get(idx);
        }
        return sum;
    }

    /**
     * Benchmark: LinkedList random access using get(index).
     * LinkedList must traverse from head/tail for each access.
     *
     * @return the accessed value
     */
    @Benchmark
    public int benchmarkLinkedListRandomAccess() {
        int sum = 0;
        for (int idx : randomIndices) {
            sum += linkedList.get(idx);
        }
        return sum;
    }

    /**
     * Benchmark: ArrayList sequential access using iterator.
     *
     * @return sum of all values
     */
    @Benchmark
    public int benchmarkArrayListSequentialAccess() {
        int sum = 0;
        for (Integer value : arrayList) {
            sum += value;
        }
        return sum;
    }

    /**
     * Benchmark: LinkedList sequential access using iterator.
     * LinkedList iterator is efficient for sequential traversal.
     *
     * @return sum of all values
     */
    @Benchmark
    public int benchmarkLinkedListSequentialAccess() {
        int sum = 0;
        for (Integer value : linkedList) {
            sum += value;
        }
        return sum;
    }

    /**
     * Benchmark: HashMap get operations.
     *
     * @return sum of retrieved values
     */
    @Benchmark
    public int benchmarkHashMapGet() {
        int sum = 0;
        for (Integer key : lookupKeys) {
            Integer value = hashMap.get(key);
            if (value != null) {
                sum += value;
            }
        }
        return sum;
    }

    /**
     * Benchmark: TreeMap get operations.
     *
     * @return sum of retrieved values
     */
    @Benchmark
    public int benchmarkTreeMapGet() {
        int sum = 0;
        for (Integer key : lookupKeys) {
            Integer value = treeMap.get(key);
            if (value != null) {
                sum += value;
            }
        }
        return sum;
    }

    /**
     * Benchmark: HashSet contains operations.
     *
     * @return count of found elements
     */
    @Benchmark
    public int benchmarkHashSetContains() {
        int count = 0;
        for (Integer key : lookupKeys) {
            if (hashSet.contains(key)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Benchmark: TreeSet contains operations.
     *
     * @return count of found elements
     */
    @Benchmark
    public int benchmarkTreeSetContains() {
        int count = 0;
        for (Integer key : lookupKeys) {
            if (treeSet.contains(key)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Main method to run collection benchmarks.
     *
     * @param args command line arguments
     * @throws RunnerException if the benchmark fails to run
     */
    public static void main(String[] args) throws RunnerException {
        Options options = new OptionsBuilder()
                .include(CollectionBenchmark.class.getSimpleName())
                .build();
        new Runner(options).run();
    }
}
