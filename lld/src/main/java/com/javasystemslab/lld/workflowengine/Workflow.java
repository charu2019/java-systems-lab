package com.javasystemslab.lld.workflowengine;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a workflow composed of multiple steps with dependencies.
 * Supports validation for cycles and missing dependencies.
 *
 * <p>Usage example:
 * <pre>{@code
 * Workflow wf = new Workflow("wf-1", "Data Processing");
 * wf.addStep(step1);
 * wf.addStep(step2);
 * wf.validate();
 * }</pre>
 */
public class Workflow {

    /**
     * Status of the overall workflow.
     */
    public enum WorkflowStatus {
        PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
    }

    private final String workflowId;
    private final String name;
    private final Map<String, WorkflowStep> steps;
    private volatile WorkflowStatus status;
    private volatile LocalDateTime startTime;
    private volatile LocalDateTime endTime;
    private final Map<String, Object> context;

    /**
     * Creates a new Workflow.
     *
     * @param workflowId unique identifier
     * @param name       human-readable name
     */
    public Workflow(String workflowId, String name) {
        this.workflowId = Objects.requireNonNull(workflowId, "Workflow ID cannot be null");
        this.name = Objects.requireNonNull(name, "Name cannot be null");
        this.steps = new LinkedHashMap<>();
        this.status = WorkflowStatus.PENDING;
        this.context = new LinkedHashMap<>();
    }

    /**
     * Adds a step to the workflow.
     *
     * @param step the step to add
     * @throws IllegalArgumentException if a step with the same ID already exists
     */
    public void addStep(WorkflowStep step) {
        if (steps.containsKey(step.getStepId())) {
            throw new IllegalArgumentException(
                    "Step with ID '%s' already exists".formatted(step.getStepId()));
        }
        steps.put(step.getStepId(), step);
    }

    /**
     * Removes a step from the workflow.
     *
     * @param stepId the ID of the step to remove
     * @return true if the step was found and removed
     */
    public boolean removeStep(String stepId) {
        return steps.remove(stepId) != null;
    }

    /**
     * Validates the workflow for:
     * 1. Missing dependencies (references to non-existent steps)
     * 2. Cycles in the dependency graph
     *
     * @throws IllegalStateException if validation fails
     */
    public void validate() {
        // Check for missing dependencies
        for (WorkflowStep step : steps.values()) {
            for (String depId : step.getDependsOn()) {
                if (!steps.containsKey(depId)) {
                    throw new IllegalStateException(
                            "Step '%s' depends on non-existent step '%s'"
                                    .formatted(step.getStepId(), depId));
                }
            }
        }

        // Check for cycles using DFS
        if (hasCycle()) {
            throw new IllegalStateException("Workflow contains a circular dependency");
        }
    }

    /**
     * Detects cycles in the dependency graph using DFS.
     *
     * @return true if a cycle exists
     */
    private boolean hasCycle() {
        Map<String, Integer> state = new LinkedHashMap<>();
        for (String stepId : steps.keySet()) {
            state.put(stepId, 0); // 0 = unvisited
        }

        for (String stepId : steps.keySet()) {
            if (state.get(stepId) == 0) {
                if (dfs(stepId, state)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean dfs(String stepId, Map<String, Integer> state) {
        state.put(stepId, 1); // 1 = in progress

        WorkflowStep step = steps.get(stepId);
        if (step != null) {
            for (String depId : step.getDependsOn()) {
                int depState = state.getOrDefault(depId, 0);
                if (depState == 1) {
                    return true; // Cycle found
                }
                if (depState == 0) {
                    if (dfs(depId, state)) {
                        return true;
                    }
                }
            }
        }

        state.put(stepId, 2); // 2 = completed
        return false;
    }

    /**
     * Returns steps in topological order (respects dependencies).
     *
     * @return ordered list of step IDs
     * @throws IllegalStateException if the graph has cycles
     */
    public List<String> getExecutionOrder() {
        validate();

        List<String> result = new ArrayList<>();
        Map<String, Integer> inDegree = new LinkedHashMap<>();

        // Calculate in-degrees
        for (String stepId : steps.keySet()) {
            inDegree.put(stepId, 0);
        }
        for (WorkflowStep step : steps.values()) {
            for (String depId : step.getDependsOn()) {
                inDegree.merge(depId, 1, Integer::sum);
            }
        }

        // BFS/Kahn's algorithm
        List<String> queue = new ArrayList<>();
        for (var entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.add(entry.getKey());
            }
        }

        int index = 0;
        while (index < queue.size()) {
            String current = queue.get(index++);
            result.add(current);

            WorkflowStep step = steps.get(current);
            if (step != null) {
                for (String dependent : steps.keySet()) {
                    WorkflowStep depStep = steps.get(dependent);
                    if (depStep != null && depStep.getDependsOn().contains(current)) {
                        int newDegree = inDegree.get(dependent) - 1;
                        inDegree.put(dependent, newDegree);
                        if (newDegree == 0) {
                            queue.add(dependent);
                        }
                    }
                }
            }
        }

        if (result.size() != steps.size()) {
            throw new IllegalStateException("Cannot determine execution order (possible cycle)");
        }

        return result;
    }

    /**
     * Checks if all steps are completed.
     *
     * @return true if the workflow is complete
     */
    public boolean isComplete() {
        return steps.values().stream()
                .allMatch(s -> s.getStatus() == WorkflowStep.StepStatus.COMPLETED);
    }

    /**
     * Cancels the workflow.
     */
    public void cancel() {
        this.status = WorkflowStatus.CANCELLED;
        for (WorkflowStep step : steps.values()) {
            if (step.getStatus() == WorkflowStep.StepStatus.PENDING
                    || step.getStatus() == WorkflowStep.StepStatus.RUNNING) {
                step.setStatus(WorkflowStep.StepStatus.SKIPPED);
            }
        }
    }

    /**
     * Returns a snapshot of all step statuses.
     *
     * @return map of step ID to status
     */
    public Map<String, WorkflowStep.StepStatus> getStepStatuses() {
        Map<String, WorkflowStep.StepStatus> statuses = new LinkedHashMap<>();
        for (var entry : steps.entrySet()) {
            statuses.put(entry.getKey(), entry.getValue().getStatus());
        }
        return statuses;
    }

    // Getters and setters
    public String getWorkflowId() { return workflowId; }
    public String getName() { return name; }
    public Map<String, WorkflowStep> getSteps() { return Map.copyOf(steps); }
    public WorkflowStatus getStatus() { return status; }
    public void setStatus(WorkflowStatus status) { this.status = status; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public Map<String, Object> getContext() { return context; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Workflow workflow = (Workflow) o;
        return workflowId.equals(workflow.workflowId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(workflowId);
    }

    @Override
    public String toString() {
        return "Workflow{id='%s', name='%s', status=%s, steps=%d}".formatted(
                workflowId, name, status, steps.size());
    }
}
