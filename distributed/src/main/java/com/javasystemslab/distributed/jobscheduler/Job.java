package com.javasystemslab.distributed.jobscheduler;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Represents a unit of work in the job scheduler.
 * Tracks identity, status, retry information, timing, and failure details.
 */
public class Job {

    private final UUID jobId;
    private final String name;
    private final Runnable task;
    private volatile JobStatus status;
    private final int maxRetries;
    private volatile int retryCount;
    private final LocalDateTime createdAt;
    private volatile LocalDateTime scheduledAt;
    private volatile LocalDateTime completedAt;
    private volatile String failureReason;

    /**
     * Creates a job with default retry count of 0.
     *
     * @param name the human-readable job name
     * @param task the runnable task to execute
     */
    public Job(String name, Runnable task) {
        this(name, task, 3);
    }

    /**
     * Creates a job with specified retry count.
     *
     * @param name       the human-readable job name
     * @param task       the runnable task to execute
     * @param maxRetries the maximum number of retry attempts
     */
    public Job(String name, Runnable task, int maxRetries) {
        this.jobId = UUID.randomUUID();
        this.name = name;
        this.task = task;
        this.maxRetries = maxRetries;
        this.retryCount = 0;
        this.status = JobStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    /**
     * Executes the task and updates the job status accordingly.
     *
     * @throws RuntimeException if the task fails
     */
    public void execute() {
        this.status = JobStatus.RUNNING;
        try {
            task.run();
            this.status = JobStatus.COMPLETED;
            this.completedAt = LocalDateTime.now();
        } catch (Exception e) {
            this.failureReason = e.getMessage();
            if (retryCount < maxRetries) {
                this.retryCount++;
                this.status = JobStatus.PENDING; // Will be retried
            } else {
                this.status = JobStatus.FAILED;
                this.completedAt = LocalDateTime.now();
            }
        }
    }

    /**
     * Checks whether this job can be retried.
     *
     * @return true if retry count is below max retries
     */
    public boolean canRetry() {
        return retryCount < maxRetries;
    }

    /**
     * Checks whether the job has finished (completed, failed, or cancelled).
     *
     * @return true if finished
     */
    public boolean isFinished() {
        return status == JobStatus.COMPLETED
                || status == JobStatus.FAILED
                || status == JobStatus.CANCELLED;
    }

    // --- Getters ---

    public UUID getJobId() { return jobId; }
    public String getName() { return name; }
    public Runnable getTask() { return task; }
    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }
    public int getMaxRetries() { return maxRetries; }
    public int getRetryCount() { return retryCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(LocalDateTime scheduledAt) { this.scheduledAt = scheduledAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public String getFailureReason() { return failureReason; }

    @Override
    public String toString() {
        return String.format("Job{id=%s, name='%s', status=%s, retries=%d/%d}",
                jobId.toString().substring(0, 8), name, status, retryCount, maxRetries);
    }
}
