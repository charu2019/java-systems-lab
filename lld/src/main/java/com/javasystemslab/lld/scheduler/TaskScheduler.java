package com.javasystemslab.lld.scheduler;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Thread-safe task scheduler using cron expressions.
 * Manages task lifecycle, scheduling, and execution using a priority queue.
 *
 * <p>Usage example:
 * <pre>{@code
 * TaskScheduler scheduler = new TaskScheduler();
 * scheduler.schedule("*&#47;5 * * * *", () -> System.out.println("Hello!"));
 * scheduler.start();
 * }</pre>
 */
public class TaskScheduler {

    private final Map<String, ScheduledTask> tasks;
    private final PriorityQueue<ScheduledTask> taskQueue;
    private ScheduledExecutorService schedulerService;
    private volatile boolean running;

    public TaskScheduler() {
        this.tasks = new ConcurrentHashMap<>();
        this.taskQueue = new PriorityQueue<>();
        this.running = false;
    }

    /**
     * Schedules a new task with a cron expression.
     *
     * @param cronExpression the cron schedule
     * @param task           the runnable to execute
     * @return the task ID
     */
    public String schedule(String cronExpression, Runnable task) {
        return schedule(cronExpression, task, "task-" + System.nanoTime());
    }

    /**
     * Schedules a new task with a specified ID.
     *
     * @param cronExpression the cron schedule
     * @param task           the runnable to execute
     * @param taskId         the unique task identifier
     * @return the task ID
     */
    public String schedule(String cronExpression, Runnable task, String taskId) {
        CronExpression cron = new CronExpression(cronExpression);
        ScheduledTask scheduledTask = new ScheduledTask(taskId, cron, task);

        tasks.put(taskId, scheduledTask);
        taskQueue.add(scheduledTask);

        System.out.printf("Scheduled task '%s' with cron '%s', next run: %s%n",
                taskId, cronExpression,
                scheduledTask.getNextRun() != null
                        ? scheduledTask.getNextRun().toLocalTime() : "none");
        return taskId;
    }

    /**
     * Unschedules a task by ID.
     *
     * @param taskId the task to remove
     * @return true if the task was found and removed
     */
    public boolean unschedule(String taskId) {
        ScheduledTask task = tasks.remove(taskId);
        if (task != null) {
            task.cancel();
            taskQueue.remove(task);
            System.out.println("Unscheduled task: " + taskId);
            return true;
        }
        return false;
    }

    /**
     * Starts the scheduler. Checks for due tasks every second.
     */
    public void start() {
        if (running) return;

        running = true;
        schedulerService = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "task-scheduler-thread");
            t.setDaemon(true);
            return t;
        });

        schedulerService.scheduleAtFixedRate(this::tick, 0, 1, TimeUnit.SECONDS);
        System.out.println("Task scheduler started");
    }

    /**
     * Stops the scheduler gracefully.
     */
    public void stop() {
        running = false;
        if (schedulerService != null) {
            schedulerService.shutdownNow();
            try {
                schedulerService.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println("Task scheduler stopped");
    }

    /**
     * Single scheduler tick: checks all tasks and runs due ones.
     */
    private void tick() {
        LocalDateTime now = LocalDateTime.now();

        for (ScheduledTask task : tasks.values()) {
            if (task.shouldRun(now)) {
                try {
                    task.execute();
                } catch (Exception e) {
                    System.err.printf("Error executing task %s: %s%n",
                            task.getTaskId(), e.getMessage());
                }
            }
        }
    }

    /**
     * Manually triggers a tick for testing.
     */
    public void triggerTick() {
        tick();
    }

    /**
     * Returns the number of active tasks.
     *
     * @return count of active tasks
     */
    public int getActiveTaskCount() {
        return (int) tasks.values().stream()
                .filter(ScheduledTask::isActive)
                .count();
    }

    /**
     * Returns the total number of managed tasks.
     *
     * @return total task count
     */
    public int getTaskCount() {
        return tasks.size();
    }

    /**
     * Returns task status information.
     *
     * @return map of task ID to status string
     */
    public Map<String, String> getTaskStatuses() {
        return tasks.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().toString()));
    }

    /**
     * Returns the scheduler status.
     *
     * @return formatted status string
     */
    public String getStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Task Scheduler Status ===\n");
        sb.append("Running: ").append(running).append("\n");
        sb.append("Total tasks: ").append(tasks.size()).append("\n");
        sb.append("Active tasks: ").append(getActiveTaskCount()).append("\n");
        for (ScheduledTask task : tasks.values()) {
            sb.append("  ").append(task).append("\n");
        }
        return sb.toString();
    }

    /**
     * Demo of the task scheduler.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("========================================");
        System.out.println("       TASK SCHEDULER DEMO");
        System.out.println("========================================\n");

        TaskScheduler scheduler = new TaskScheduler();

        // Schedule various tasks
        scheduler.schedule("* * * * *", () ->
                System.out.println("  [Every minute] Running at " + LocalDateTime.now().toLocalTime()));

        scheduler.schedule("*/30 * * * *", () ->
                System.out.println("  [Every 30 sec] Running at " + LocalDateTime.now().toLocalTime()));

        scheduler.schedule("0 * * * *", () ->
                System.out.println("  [Every hour] Running at " + LocalDateTime.now().toLocalTime()));

        scheduler.schedule("0 9,12,18 * * *", () ->
                System.out.println("  [9/12/18 o'clock] Running at " + LocalDateTime.now().toLocalTime()));

        System.out.println("\n" + scheduler.getStatus());

        // Start scheduler for a short demo
        System.out.println("--- Starting Scheduler (3 second demo) ---");
        scheduler.start();

        Thread.sleep(3000);

        // Unschedule a task
        System.out.println("\n--- Unscheduling one task ---");
        Map<String, String> statuses = scheduler.getTaskStatuses();
        String firstTaskId = statuses.keySet().iterator().hasNext()
                ? statuses.keySet().iterator().next() : null;
        if (firstTaskId != null) {
            scheduler.unschedule(firstTaskId);
        }

        Thread.sleep(2000);

        scheduler.stop();

        System.out.println("\n--- Final Status ---");
        System.out.println(scheduler.getStatus());
    }
}
