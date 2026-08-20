package com.javasystemslab.lld.workflowengine;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable result object representing the outcome of a workflow execution.
 * Contains step results, status, timing information, and any error details.
 *
 * <p>Usage example:
 * <pre>{@code
 * WorkflowResult result = new WorkflowResult("wf-1", stepResults,
 *     Workflow.WorkflowStatus.COMPLETED, null, start, end);
 * System.out.println("Duration: " + result.getDuration());
 * }</pre>
 */
public final class WorkflowResult {

    /**
     * Creates a successful workflow result.
     *
     * @param workflowId  the workflow ID
     * @param stepResults map of step IDs to their output data
     * @param startTime   when the workflow started
     * @param endTime     when the workflow finished
     * @return a completed workflow result
     */
    public static WorkflowResult success(String workflowId,
                                         Map<String, Object> stepResults,
                                         LocalDateTime startTime,
                                         LocalDateTime endTime) {
        return new WorkflowResult(workflowId, stepResults,
                Workflow.WorkflowStatus.COMPLETED, null, startTime, endTime);
    }

    /**
     * Creates a failed workflow result.
     *
     * @param workflowId  the workflow ID
     * @param stepResults map of step IDs to their output data (partial)
     * @param errorMessage the error that caused failure
     * @param startTime   when the workflow started
     * @param endTime     when the workflow failed
     * @return a failed workflow result
     */
    public static WorkflowResult failure(String workflowId,
                                         Map<String, Object> stepResults,
                                         String errorMessage,
                                         LocalDateTime startTime,
                                         LocalDateTime endTime) {
        return new WorkflowResult(workflowId, stepResults,
                Workflow.WorkflowStatus.FAILED, errorMessage, startTime, endTime);
    }

    private final String workflowId;
    private final Map<String, Object> stepResults;
    private final Workflow.WorkflowStatus status;
    private final String errorMessage;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final Duration duration;

    /**
     * Creates a WorkflowResult.
     *
     * @param workflowId  the workflow ID
     * @param stepResults map of step IDs to output data
     * @param status      the final workflow status
     * @param errorMessage error message if failed, null otherwise
     * @param startTime   when execution started
     * @param endTime     when execution ended
     */
    public WorkflowResult(String workflowId,
                          Map<String, Object> stepResults,
                          Workflow.WorkflowStatus status,
                          String errorMessage,
                          LocalDateTime startTime,
                          LocalDateTime endTime) {
        this.workflowId = Objects.requireNonNull(workflowId);
        this.stepResults = Map.copyOf(Objects.requireNonNull(stepResults));
        this.status = Objects.requireNonNull(status);
        this.errorMessage = errorMessage;
        this.startTime = Objects.requireNonNull(startTime);
        this.endTime = Objects.requireNonNull(endTime);
        this.duration = Duration.between(startTime, endTime);
    }

    public String getWorkflowId() { return workflowId; }
    public Map<String, Object> getStepResults() { return stepResults; }
    public Workflow.WorkflowStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public Duration getDuration() { return duration; }

    /**
     * Returns whether the workflow completed successfully.
     */
    public boolean isSuccess() {
        return status == Workflow.WorkflowStatus.COMPLETED;
    }

    /**
     * Returns the result of a specific step.
     *
     * @param stepId the step ID
     * @return the step's output data, or null if not found
     */
    public Object getStepResult(String stepId) {
        return stepResults.get(stepId);
    }

    @Override
    public String toString() {
        return "WorkflowResult{workflowId='%s', status=%s, duration=%s, steps=%d}".formatted(
                workflowId, status, duration, stepResults.size());
    }
}
