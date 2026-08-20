package com.javasystemslab.lld.scheduler;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a scheduled task with a cron expression and execution logic.
 * Implements Comparable for priority queue ordering based on next run time.
 *
 * <p>Usage example:
 * <pre>{@code
 * ScheduledTask task = new ScheduledTask("task-1", cronExpr, () -> System.out.println("Running!"));
 * }</pre>
 */
public class ScheduledTask implements Comparable<ScheduledTask> {

    /**
     * Status of a scheduled task.
     */
    public enum TaskStatus {
        PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
    }

    private final String taskId;
    private final CronExpression cronExpression;
    private final Runnable task;
    private final LocalDateTime createdAt;
    private volatile LocalDateTime lastRun;
    private volatile LocalDateTime nextRun;
    private volatile TaskStatus status;
    private volatile int executionCount;
    private final int maxRetries;
    private volatile int retryCount;

    /**
     * Creates a new ScheduledTask.
     *
     * @param taskId         unique identifier for the task
     * @param cronExpression the cron schedule for this task
     * @param task           the runnable to execute
     */
    public ScheduledTask(String taskId, CronExpression cronExpression, Runnable task) {
        this(taskId, cronExpression, task, 3);
    }

    /**
     * Creates a new ScheduledTask with retry configuration.
     *
     * @param taskId         unique identifier
     * @param cronExpression the cron schedule
     * @param task           the runnable to execute
     * @param maxRetries     maximum number of retries on failure
     */
    public ScheduledTask(String taskId, CronExpression cronExpression,
                         Runnable task, int maxRetries) {
        this.taskId = Objects.requireNonNull(taskId, "Task ID cannot be null");
        this.cronExpression = Objects.requireNonNull(cronExpression, "Cron expression cannot be null");
        this.task = Objects.requireNonNull(task, "Task cannot be null");
        this.maxRetries = maxRetries;
        this.createdAt = LocalDateTime.now();
        this.lastRun = null;
        this.nextRun = calculateNextRun(createdAt);
        this.status = TaskStatus.PENDING;
        this.executionCount = 0;
        this.retryCount = 0;
    }

    /**
     * Executes the task and updates state.
     *
     * @throws RuntimeException if the task fails and retries are exhausted
     */
    public void execute() {
        if (status == TaskStatus.CANCELLED) {
            return;
        }

        status = TaskStatus.RUNNING;
        lastRun = LocalDateTime.now();

        try {
            task.run();
            status = TaskStatus.COMPLETED;
            executionCount++;
            retryCount = 0;
        } catch (Exception e) {
            if (retryCount < maxRetries) {
                retryCount++;
                status = TaskStatus.PENDING;
                System.out.printf("Task %s failed (retry %d/%d): %s%n",
                        taskId, retryCount, maxRetries, e.getMessage());
            } else {
                status = TaskStatus.FAILED;
                System.out.printf("Task %s failed permanently after %d retries: %s%n",
                        taskId, maxRetries, e.getMessage());
            }
        }

        // Schedule next run
        if (status == TaskStatus.COMPLETED) {
            nextRun = calculateNextRun(LocalDateTime.now());
        }
    }

    /**
     * Calculates the next run time after the given time.
     *
     * @param after the time to search from
     * @return the next matching time
     */
    public LocalDateTime calculateNextRun(LocalDateTime after) {
        var nextTimes = cronExpression.getNextExecutions(after, 1);
        return nextTimes.isEmpty() ? null : nextTimes.get(0);
    }

    /**
     * Cancels this task.
     */
    public void cancel() {
        this.status = TaskStatus.CANCELLED;
    }

    /**
     * Determines if this task should run at the given time.
     *
     * @param now the current time
     * @return true if the task should execute
     */
    public boolean shouldRun(LocalDateTime now) {
        return status != TaskStatus.CANCELLED
                && status != TaskStatus.FAILED
                && nextRun != null
                && !now.isBefore(nextRun);
    }

    /**
     * Orders tasks by next run time (earliest first).
     */
    @Override
    public int compareTo(ScheduledTask other) {
        if (this.nextRun == null && other.nextRun == null) return 0;
        if (this.nextRun == null) return 1;
        if (other.nextRun == null) return -1;
        return this.nextRun.compareTo(other.nextRun);
    }

    // Getters
    public String getTaskId() { return taskId; }
    public CronExpression getCronExpression() { return cronExpression; }
    public LocalDateTime getLastRun() { return lastRun; }
    public LocalDateTime getNextRun() { return nextRun; }
    public TaskStatus getStatus() { return status; }
    public int getExecutionCount() { return executionCount; }
    public int getRetryCount() { return retryCount; }
    public boolean isActive() { return status != TaskStatus.CANCELLED && status != TaskStatus.FAILED; }

    @Override
    public String toString() {
        return "ScheduledTask{id='%s', cron='%s', status=%s, nextRun=%s, runs=%d}".formatted(
                taskId, cronExpression.getExpression(), status,
                nextRun != null ? nextRun.toLocalTime() : "none", executionCount);
    }

    /**
     * Demo of ScheduledTask.
     */
    public static void main(String[] args) {
        System.out.println("=== Scheduled Task Demo ===\n");

        CronExpression everyMinute = new CronExpression("* * * * *");
        ScheduledTask task = new ScheduledTask("demo-task", everyMinute,
                () -> System.out.println("Task executed at " + LocalDateTime.now()));

        System.out.println("Task: " + task);
        System.out.println("Should run now? " + task.shouldRun(LocalDateTime.now()));

        // Simulate execution
        task.execute();
        System.out.println("After execution: " + task);

        // Show ordering
        CronExpression hourly = new CronExpression("0 * * * *");
        ScheduledTask task1 = new ScheduledTask("task-1", everyMinute, () -> {});
        ScheduledTask task2 = new ScheduledTask("task-2", hourly, () -> {});

        System.out.println("\nTask comparison (earlier nextRun comes first):");
        System.out.println("  task-1 nextRun: " + task1.getNextRun());
        System.out.println("  task-2 nextRun: " + task2.getNextRun());
        System.out.println("  task-1 < task-2? " + (task1.compareTo(task2) < 0));
    }
}
