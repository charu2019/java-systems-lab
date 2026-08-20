package com.javasystemslab.distributed.jobscheduler;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A worker thread that pulls jobs from a queue and executes them.
 * Tracks execution statistics: jobs executed, failures, and average execution time.
 */
public class Worker implements Runnable {

    private final String workerId;
    private final BlockingQueue<Job> jobQueue;
    private final AtomicBoolean running;
    private final AtomicBoolean idle;
    private final AtomicInteger jobsExecuted;
    private final AtomicInteger jobsFailed;
    private final AtomicLong totalExecutionTimeNanos;

    /**
     * Creates a worker that reads from the given job queue.
     *
     * @param workerId unique identifier for this worker
     * @param jobQueue the shared queue of pending jobs
     */
    public Worker(String workerId, BlockingQueue<Job> jobQueue) {
        this.workerId = workerId;
        this.jobQueue = jobQueue;
        this.running = new AtomicBoolean(true);
        this.idle = new AtomicBoolean(true);
        this.jobsExecuted = new AtomicInteger(0);
        this.jobsFailed = new AtomicInteger(0);
        this.totalExecutionTimeNanos = new AtomicLong(0);
    }

    /**
     * Main run loop. Pulls jobs from the queue and executes them until stopped.
     */
    @Override
    public void run() {
        while (running.get()) {
            try {
                idle.set(true);
                Job job = jobQueue.take(); // Blocks until a job is available
                idle.set(false);

                long start = System.nanoTime();
                try {
                    job.execute();
                } finally {
                    long elapsed = System.nanoTime() - start;
                    totalExecutionTimeNanos.addAndGet(elapsed);
                }

                jobsExecuted.incrementAndGet();
                if (job.getStatus() == JobStatus.FAILED) {
                    jobsFailed.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /**
     * Signals the worker to stop after finishing the current job.
     */
    public void stop() {
        running.set(false);
        // Interrupt the take() if blocked
        Thread.currentThread().interrupt();
    }

    /**
     * Returns whether the worker is currently idle (waiting for a job).
     */
    public boolean isIdle() {
        return idle.get();
    }

    /**
     * Returns the worker identifier.
     */
    public String getWorkerId() {
        return workerId;
    }

    /**
     * Returns the number of jobs successfully executed by this worker.
     */
    public int getJobsExecuted() {
        return jobsExecuted.get();
    }

    /**
     * Returns the number of jobs that failed (including retries exhausted).
     */
    public int getJobsFailed() {
        return jobsFailed.get();
    }

    /**
     * Returns the average execution time in milliseconds.
     */
    public double getAvgExecutionTimeMs() {
        int executed = jobsExecuted.get();
        if (executed == 0) return 0.0;
        return (totalExecutionTimeNanos.get() / (double) executed) / 1_000_000.0;
    }

    /**
     * Returns true if the worker is still running.
     */
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public String toString() {
        return String.format("Worker{id='%s', idle=%b, executed=%d, failed=%d, avgTime=%.2fms}",
                workerId, idle.get(), jobsExecuted.get(), jobsFailed.get(), getAvgExecutionTimeMs());
    }
}
