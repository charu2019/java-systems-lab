package com.javasystemslab.distributed.jobscheduler;

/**
 * Represents the possible states of a job in the scheduler.
 */
public enum JobStatus {
    /** The job has been submitted but not yet started. */
    PENDING,
    /** The job is currently being executed by a worker. */
    RUNNING,
    /** The job completed successfully. */
    COMPLETED,
    /** The job failed and retries (if any) have been exhausted. */
    FAILED,
    /** The job was cancelled before completion. */
    CANCELLED
}
