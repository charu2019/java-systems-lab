package com.javasystemslab.distributed.jobscheduler;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Job scheduler with a pool of worker threads.
 * Supports immediate job submission, scheduled execution, cancellation, retry on failure,
 * and worker statistics reporting.
 */
public class JobScheduler {

    private final BlockingQueue<Job> jobQueue;
    private final List<Worker> workers;
    private final List<Thread> workerThreads;
    private final ConcurrentHashMap<UUID, Job> jobRegistry;
    private final ScheduledExecutorService scheduler;
    private final ConcurrentHashMap<UUID, ScheduledFuture<?>> scheduledJobs;

    /**
     * Creates a job scheduler with the specified number of worker threads.
     *
     * @param workerCount the number of worker threads to start
     */
    public JobScheduler(int workerCount) {
        this.jobQueue = new LinkedBlockingQueue<>();
        this.workers = new ArrayList<>();
        this.workerThreads = new ArrayList<>();
        this.jobRegistry = new ConcurrentHashMap<>();
        this.scheduledJobs = new ConcurrentHashMap<>();
        this.scheduler = Executors.newScheduledThreadPool(2);

        for (int i = 0; i < workerCount; i++) {
            Worker worker = new Worker("worker-" + i, jobQueue);
            Thread thread = new Thread(worker, "worker-" + i);
            thread.setDaemon(true);
            workers.add(worker);
            workerThreads.add(thread);
            thread.start();
        }
    }

    /**
     * Submits a job for immediate execution.
     *
     * @param job the job to submit
     * @return the job ID
     */
    public UUID submitJob(Job job) {
        jobRegistry.put(job.getJobId(), job);
        job.setScheduledAt(LocalDateTime.now());
        try {
            jobQueue.put(job);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            job.setStatus(JobStatus.FAILED);
            // job.setFailureReason("Scheduler interrupted during submission");
        }
        return job.getJobId();
    }

    /**
     * Schedules a job for execution at a future time.
     *
     * @param job         the job to schedule
     * @param scheduledAt the time to execute the job
     * @return the job ID
     */
    public UUID scheduleJob(Job job, LocalDateTime scheduledAt) {
        jobRegistry.put(job.getJobId(), job);
        job.setScheduledAt(scheduledAt);

        long delayMs = Duration.between(LocalDateTime.now(), scheduledAt).toMillis();
        if (delayMs < 0) delayMs = 0;

        ScheduledFuture<?> future = scheduler.schedule(
                () -> submitJob(job), delayMs, TimeUnit.MILLISECONDS);
        scheduledJobs.put(job.getJobId(), future);
        return job.getJobId();
    }

    /**
     * Cancels a pending or scheduled job.
     *
     * @param jobId the job ID to cancel
     * @return true if the job was found and cancelled
     */
    public boolean cancelJob(UUID jobId) {
        Job job = jobRegistry.get(jobId);
        if (job == null) return false;

        ScheduledFuture<?> future = scheduledJobs.remove(jobId);
        if (future != null) {
            future.cancel(false);
        }

        if (job.getStatus() == JobStatus.PENDING) {
            job.setStatus(JobStatus.CANCELLED);
            return true;
        }
        return false;
    }

    /**
     * Returns the current status of a job.
     *
     * @param jobId the job ID
     * @return the job status, or null if not found
     */
    public JobStatus getJobStatus(UUID jobId) {
        Job job = jobRegistry.get(jobId);
        return job != null ? job.getStatus() : null;
    }

    /**
     * Returns the full job object.
     *
     * @param jobId the job ID
     * @return the Job, or null
     */
    public Job getJob(UUID jobId) {
        return jobRegistry.get(jobId);
    }

    /**
     * Returns statistics for all workers.
     *
     * @return list of worker summary strings
     */
    public List<String> getWorkerStats() {
        List<String> stats = new ArrayList<>();
        for (Worker w : workers) {
            stats.add(w.toString());
        }
        return stats;
    }

    /**
     * Returns the total number of registered jobs.
     */
    public int getJobCount() {
        return jobRegistry.size();
    }

    /**
     * Returns the number of workers.
     */
    public int getWorkerCount() {
        return workers.size();
    }

    /**
     * Shuts down all workers and the scheduler.
     */
    public void shutdown() {
        for (Worker w : workers) {
            w.stop();
        }
        for (Thread t : workerThreads) {
            t.interrupt();
        }
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Demonstrates the job scheduler with immediate and delayed jobs.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Job Scheduler Demo ===\n");

        JobScheduler scheduler = new JobScheduler(3);
        System.out.println("Started " + scheduler.getWorkerCount() + " workers");

        // Submit immediate jobs
        System.out.println("\n--- Immediate Job Submission ---");
        for (int i = 0; i < 5; i++) {
            final int taskId = i;
            Job job = new Job("immediate-task-" + i, () -> {
                try {
                    long workTime = 100 + (long) (Math.random() * 300);
                    Thread.sleep(workTime);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, 2);
            UUID jobId = scheduler.submitJob(job);
            System.out.printf("  Submitted: %s -> %s%n", job.getName(),
                    jobId.toString().substring(0, 8));
        }

        // Submit a failing job with retries
        System.out.println("\n--- Failing Job with Retries ---");
        Job failingJob = new Job("failing-task", () -> {
            throw new RuntimeException("Simulated failure");
        }, 2);
        UUID failId = scheduler.submitJob(failingJob);
        System.out.printf("  Submitted: %s -> %s (maxRetries=%d)%n",
                failingJob.getName(), failId.toString().substring(0, 8), failingJob.getMaxRetries());

        // Schedule a future job
        System.out.println("\n--- Scheduled Job (2s delay) ---");
        Job scheduledJob = new Job("delayed-task", () -> {
            System.out.println("  [delayed-task] Executed at " + LocalDateTime.now());
        }, 0);
        UUID schedId = scheduler.scheduleJob(scheduledJob,
                LocalDateTime.now().plusSeconds(2));
        System.out.printf("  Scheduled: %s -> %s%n", scheduledJob.getName(),
                schedId.toString().substring(0, 8));

        // Cancel a job
        System.out.println("\n--- Cancel Job ---");
        Job cancelTarget = new Job("cancel-me", () -> {
            try { Thread.sleep(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, 0);
        UUID cancelId = scheduler.submitJob(cancelTarget);
        System.out.printf("  Submitted: %s -> %s%n", cancelTarget.getName(),
                cancelId.toString().substring(0, 8));
        Thread.sleep(50);
        boolean cancelled = scheduler.cancelJob(cancelId);
        System.out.printf("  Cancelled: %s, status: %s%n", cancelled, cancelTarget.getStatus());

        // Wait for jobs to complete
        System.out.println("\n--- Waiting for jobs to complete ---");
        Thread.sleep(3000);

        // Print job statuses
        System.out.println("\n--- Job Status Report ---");
        for (Map.Entry<UUID, Job> entry : scheduler.jobRegistry.entrySet()) {
            Job j = entry.getValue();
            System.out.printf("  %-20s status=%-10s retries=%d/%d%n",
                    j.getName(), j.getStatus(), j.getRetryCount(), j.getMaxRetries());
            if (j.getFailureReason() != null) {
                System.out.printf("    failure: %s%n", j.getFailureReason());
            }
        }

        // Print worker stats
        System.out.println("\n--- Worker Statistics ---");
        scheduler.getWorkerStats().forEach(s -> System.out.println("  " + s));

        scheduler.shutdown();
        System.out.println("\nScheduler shut down.");
    }
}
