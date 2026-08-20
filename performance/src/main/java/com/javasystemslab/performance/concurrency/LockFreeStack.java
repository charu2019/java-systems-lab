package com.javasystemslab.performance.concurrency;

import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.ThreadLocalRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Lock-free stack implementation using AtomicReference and CAS operations.
 * <p>
 * This stack uses the Compare-And-Swap (CAS) algorithm to achieve thread safety
 * without locks. It handles the ABA problem using versioned references.
 * <p>
 * The ABA problem occurs when:
 * <ol>
 *   <li>Thread 1 reads value A from the stack</li>
 *   <li>Thread 1 is preempted</li>
 *   <li>Thread 2 pops A, pushes B, then pops B and pushes A back</li>
 *   <li>Thread 1 resumes and sees A, assuming nothing changed</li>
 * </ol>
 * <p>
 * Solution: Use a version counter that increments on every modification, making
 * ABA detectable even if the value appears the same.
 *
 * @param <T> the type of elements in this stack
 * @author JavaSystemsLab
 */
public class LockFreeStack<T> {

    /**
     * Versioned reference to handle the ABA problem.
     * Each node has a unique version that increments on every modification.
     *
     * @param <T> the type of element
     */
    private static class VersionedReference<T> {
        final T reference;
        final long version;

        VersionedReference(T reference, long version) {
            this.reference = reference;
            this.version = version;
        }
    }

    /**
     * Node in the stack containing the element and next pointer.
     *
     * @param <T> the type of element
     */
    private static class Node<T> {
        final T data;
        final AtomicReference<Node<T>> next;

        Node(T data) {
            this.data = data;
            this.next = new AtomicReference<>(null);
        }
    }

    private final AtomicReference<VersionedReference<Node<T>>> head;
    private final AtomicReference<Long> size;

    /**
     * Creates an empty lock-free stack.
     */
    public LockFreeStack() {
        this.head = new AtomicReference<>(new VersionedReference<>(null, 0));
        this.size = new AtomicReference<>(0L);
    }

    /**
     * Pushes an element onto the top of the stack.
     * This operation is lock-free and can be performed concurrently by multiple threads.
     *
     * @param item the element to push
     */
    public void push(T item) {
        Node<T> newNode = new Node<>(item);
        VersionedReference<Node<T>> currentHead;
        VersionedReference<Node<T>> newHead;

        do {
            currentHead = head.get();
            newNode.next.set(currentHead.reference);
            newHead = new VersionedReference<>(newNode, currentHead.version + 1);
        } while (!head.compareAndSet(currentHead, newHead));

        size.updateAndGet(v -> v + 1);
    }

    /**
     * Removes and returns the element at the top of the stack.
     * This operation is lock-free and can be performed concurrently by multiple threads.
     *
     * @return the element at the top, or null if the stack is empty
     */
    public T pop() {
        VersionedReference<Node<T>> currentHead;
        VersionedReference<Node<T>> newHead;

        do {
            currentHead = head.get();
            if (currentHead.reference == null) {
                return null;
            }
            newHead = new VersionedReference<>(
                    currentHead.reference.next.get(),
                    currentHead.version + 1);
        } while (!head.compareAndSet(currentHead, newHead));

        size.updateAndGet(v -> v - 1);
        return currentHead.reference.data;
    }

    /**
     * Returns the element at the top of the stack without removing it.
     *
     * @return the element at the top, or null if the stack is empty
     */
    public T peek() {
        VersionedReference<Node<T>> currentHead = head.get();
        return currentHead.reference != null ? currentHead.reference.data : null;
    }

    /**
     * Returns the current number of elements in the stack.
     * This value may not be perfectly accurate in a concurrent environment.
     *
     * @return approximate number of elements
     */
    public long size() {
        return size.get();
    }

    /**
     * Returns true if the stack is empty.
     *
     * @return true if the stack has no elements
     */
    public boolean isEmpty() {
        return head.get().reference == null;
    }

    /**
     * Demonstrates the lock-free stack with a multi-threaded scenario.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Lock-Free Stack Demonstration ===\n");

        LockFreeStack<Integer> stack = new LockFreeStack<>();
        final int NUM_THREADS = 4;
        final int OPERATIONS_PER_THREAD = 100_000;

        // Single-threaded demo
        System.out.println("--- Single-Threaded Operations ---");
        for (int i = 0; i < 10; i++) {
            stack.push(i);
            System.out.printf("Pushed: %d, Size: %d%n", i, stack.size());
        }

        System.out.println("\nPopping elements:");
        while (!stack.isEmpty()) {
            Integer value = stack.pop();
            System.out.printf("Popped: %d, Size: %d%n", value, stack.size());
        }

        // Multi-threaded demo
        System.out.println("\n--- Multi-Threaded Operations ---");
        System.out.printf("Starting %d threads with %d operations each%n",
                NUM_THREADS, OPERATIONS_PER_THREAD);

        LockFreeStack<Integer> concurrentStack = new LockFreeStack<>();
        List<Thread> threads = new ArrayList<>();

        long startTime = System.nanoTime();

        // Producer threads
        for (int t = 0; t < NUM_THREADS / 2; t++) {
            final int threadId = t;
            Thread producer = new Thread(() -> {
                for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                    concurrentStack.push(threadId * OPERATIONS_PER_THREAD + i);
                }
            }, "Producer-" + t);
            threads.add(producer);
            producer.start();
        }

        // Consumer threads
        for (int t = 0; t < NUM_THREADS / 2; t++) {
            final int threadId = t;
            Thread consumer = new Thread(() -> {
                int consumed = 0;
                while (consumed < OPERATIONS_PER_THREAD) {
                    Integer value = concurrentStack.pop();
                    if (value != null) {
                        consumed++;
                    }
                    Thread.yield();
                }
            }, "Consumer-" + t);
            threads.add(consumer);
            consumer.start();
        }

        // Wait for all threads to complete
        for (Thread thread : threads) {
            thread.join();
        }

        long endTime = System.nanoTime();
        long durationMs = (endTime - startTime) / 1_000_000;

        System.out.printf("All threads completed in %d ms%n", durationMs);
        System.out.printf("Final stack size: %d%n", concurrentStack.size());
        System.out.printf("Operations per second: %,d%n",
                (long) NUM_THREADS * OPERATIONS_PER_THREAD * 1000 / durationMs);

        // Stress test with mixed operations
        System.out.println("\n--- Stress Test ---");
        LockFreeStack<Integer> stressStack = new LockFreeStack<>();
        List<Thread> stressThreads = new ArrayList<>();

        for (int t = 0; t < 8; t++) {
            final int threadId = t;
            Thread stressThread = new Thread(() -> {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 50_000; i++) {
                    if (random.nextBoolean()) {
                        stressStack.push(random.nextInt(1000));
                    } else {
                        stressStack.pop();
                    }
                }
            }, "Stress-" + t);
            stressThreads.add(stressThread);
            stressThread.start();
        }

        for (Thread thread : stressThreads) {
            thread.join();
        }

        System.out.printf("Stress test completed. Final size: %d%n", stressStack.size());
    }
}
