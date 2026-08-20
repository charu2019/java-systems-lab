package com.javasystemslab.lld.workflowengine;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Represents a single step in a workflow.
 * Each step has an action, optional dependencies, retry configuration, and timeout.
 *
 * <p>Usage example:
 * <pre>{@code
 * WorkflowStep step = new WorkflowStep("step-1", "Validate Input",
 *     data -> { data.put("validated", true); return data; });
 * step.addDependency("init");
 * }</pre>
 */
public class WorkflowStep {

    /**
     * Status of a workflow step.
     */
    public enum StepStatus {
        PENDING, RUNNING, COMPLETED, FAILED, SKIPPED, TIMED_OUT
    }

    private final String stepId;
    private final String name;
    private final Function<Map<String, Object>, Map<String, Object>> action;
    private final List<String> dependsOn;
    private final int retryCount;
    private final Duration timeout;
    private volatile StepStatus status;
    private volatile LocalDateTime startTime;
    private volatile LocalDateTime endTime;
    private volatile String errorMessage;
    private volatile int currentRetry;

    /**
     * Creates a WorkflowStep with default retry count (3) and timeout (30s).
     *
     * @param stepId unique identifier for this step
     * @param name   human-readable name
     * @param action the function to execute
     */
    public WorkflowStep(String stepId, String name,
                        Function<Map<String, Object>, Map<String, Object>> action) {
        this(stepId, name, action, new ArrayList<>(), 3, Duration.ofSeconds(30));
    }

    /**
     * Creates a WorkflowStep with full configuration.
     *
     * @param stepId     unique identifier
     * @param name       human-readable name
     * @param action     the function to execute
     * @param dependsOn  list of step IDs this step depends on
     * @param retryCount max number of retries on failure
     * @param timeout    maximum execution time
     */
    public WorkflowStep(String stepId, String name,
                        Function<Map<String, Object>, Map<String, Object>> action,
                        List<String> dependsOn, int retryCount, Duration timeout) {
        this.stepId = Objects.requireNonNull(stepId, "Step ID cannot be null");
        this.name = Objects.requireNonNull(name, "Name cannot be null");
        this.action = Objects.requireNonNull(action, "Action cannot be null");
        this.dependsOn = new ArrayList<>(dependsOn);
        this.retryCount = retryCount;
        this.timeout = timeout;
        this.status = StepStatus.PENDING;
        this.currentRetry = 0;
    }

    /**
     * Executes this step with the given shared context.
     * Retries on failure up to the configured retry count.
     *
     * @param context the shared workflow context (input/output data)
     * @return the updated context after execution
     * @throws RuntimeException if execution fails after all retries
     */
    public Map<String, Object> execute(Map<String, Object> context) {
        startTime = LocalDateTime.now();
        status = StepStatus.RUNNING;
        errorMessage = null;

        while (currentRetry <= retryCount) {
            try {
                Map<String, Object> result = action.apply(context);
                status = StepStatus.COMPLETED;
                endTime = LocalDateTime.now();
                return result;
            } catch (Exception e) {
                currentRetry++;
                errorMessage = e.getMessage();

                if (currentRetry > retryCount) {
                    status = StepStatus.FAILED;
                    endTime = LocalDateTime.now();
                    throw new RuntimeException(
                            "Step '%s' failed after %d retries: %s"
                                    .formatted(stepId, retryCount, e.getMessage()), e);
                }

                System.out.printf("  Step '%s' failed (retry %d/%d): %s%n",
                        stepId, currentRetry, retryCount, e.getMessage());

                // Exponential backoff
                try {
                    Thread.sleep(100L * currentRetry);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    status = StepStatus.FAILED;
                    endTime = LocalDateTime.now();
                    throw new RuntimeException("Step interrupted", ie);
                }
            }
        }

        status = StepStatus.FAILED;
        endTime = LocalDateTime.now();
        return context;
    }

    /**
     * Adds a dependency on another step.
     *
     * @param stepId the ID of the step this one depends on
     */
    public void addDependency(String stepId) {
        if (!dependsOn.contains(stepId)) {
            dependsOn.add(stepId);
        }
    }

    /**
     * Checks if this step has all dependencies satisfied.
     *
     * @param completedSteps set of completed step IDs
     * @return true if all dependencies are met
     */
    public boolean areDependenciesMet(Map<String, StepStatus> completedSteps) {
        return dependsOn.stream()
                .allMatch(dep -> completedSteps.getOrDefault(dep, StepStatus.PENDING)
                        == StepStatus.COMPLETED);
    }

    /**
     * Returns the duration of this step's execution.
     *
     * @return the duration, or null if not yet executed
     */
    public Duration getDuration() {
        if (startTime == null) return null;
        LocalDateTime end = endTime != null ? endTime : LocalDateTime.now();
        return Duration.between(startTime, end);
    }

    // Getters
    public String getStepId() { return stepId; }
    public String getName() { return name; }
    public Function<Map<String, Object>, Map<String, Object>> getAction() { return action; }
    public List<String> getDependsOn() { return List.copyOf(dependsOn); }
    public int getRetryCount() { return retryCount; }
    public Duration getTimeout() { return timeout; }
    public StepStatus getStatus() { return status; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getErrorMessage() { return errorMessage; }
    public int getCurrentRetry() { return currentRetry; }

    public void setStatus(StepStatus status) { this.status = status; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WorkflowStep that = (WorkflowStep) o;
        return stepId.equals(that.stepId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(stepId);
    }

    @Override
    public String toString() {
        return "WorkflowStep{id='%s', name='%s', status=%s, deps=%s}".formatted(
                stepId, name, status, dependsOn);
    }
}
