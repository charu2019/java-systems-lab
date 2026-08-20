package com.javasystemslab.lld.workflowengine;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Engine that executes workflows with dependency resolution.
 * Supports sequential and parallel execution of independent steps.
 * Handles step failures and retries.
 *
 * <p>Usage example:
 * <pre>{@code
 * WorkflowEngine engine = new WorkflowEngine();
 * WorkflowResult result = engine.execute(workflow);
 * }</pre>
 */
public class WorkflowEngine {

    private final ExecutorService executorService;

    /**
     * Creates a WorkflowEngine with a default thread pool.
     */
    public WorkflowEngine() {
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "workflow-worker");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Creates a WorkflowEngine with a custom executor.
     *
     * @param executorService the executor to use for parallel execution
     */
    public WorkflowEngine(ExecutorService executorService) {
        this.executorService = executorService;
    }

    /**
     * Executes a workflow, resolving dependencies and running steps in order.
     * Independent steps (no dependencies between them) run in parallel.
     *
     * @param workflow the workflow to execute
     * @return the workflow result
     * @throws IllegalStateException if the workflow is invalid
     */
    public WorkflowResult execute(Workflow workflow) {
        workflow.validate();
        workflow.setStatus(Workflow.WorkflowStatus.RUNNING);
        workflow.setStartTime(LocalDateTime.now());

        System.out.printf("Executing workflow '%s' (%s) with %d steps%n",
                workflow.getWorkflowId(), workflow.getName(),
                workflow.getSteps().size());

        List<String> executionOrder = workflow.getExecutionOrder();
        Map<String, Object> stepResults = new ConcurrentHashMap<>();
        Map<String, WorkflowStep.StepStatus> stepStatuses = new ConcurrentHashMap<>();

        String failedStepId = null;
        String errorMessage = null;

        try {
            int level = 0;
            while (!executionOrder.isEmpty()) {
                // Find steps whose dependencies are all satisfied
                List<String> readySteps = new ArrayList<>();
                for (String stepId : executionOrder) {
                    WorkflowStep step = workflow.getSteps().get(stepId);
                    if (step.areDependenciesMet(stepStatuses)) {
                        readySteps.add(stepId);
                    }
                }

                if (readySteps.isEmpty() && !executionOrder.isEmpty()) {
                    throw new IllegalStateException(
                            "Deadlock detected: no steps can proceed. Remaining: "
                                    + executionOrder);
                }

                // Execute ready steps in parallel
                System.out.printf("  Level %d: executing %d steps in parallel: %s%n",
                        level, readySteps.size(), readySteps);

                List<CompletableFuture<Void>> futures = new ArrayList<>();
                for (String stepId : readySteps) {
                    WorkflowStep step = workflow.getSteps().get(stepId);
                    futures.add(CompletableFuture.runAsync(() -> {
                        try {
                            Map<String, Object> result = step.execute(
                                    new LinkedHashMap<>(stepResults));
                            stepResults.putAll(result);
                            stepStatuses.put(stepId, WorkflowStep.StepStatus.COMPLETED);
                        } catch (Exception e) {
                            stepStatuses.put(stepId, WorkflowStep.StepStatus.FAILED);
                            throw new RuntimeException(e);
                        }
                    }, executorService));
                }

                // Wait for all parallel steps to complete
                try {
                    CompletableFuture.allOf(
                            futures.toArray(new CompletableFuture[0])).join();
                } catch (java.util.concurrent.CompletionException e) {
                    // Find which step failed
                    Throwable cause = e.getCause();
                    if (cause instanceof RuntimeException re) {
                        Throwable innerCause = re.getCause();
                        if (innerCause instanceof RuntimeException innerRe) {
                            // Extract step info from the error
                            errorMessage = innerRe.getMessage();
                        } else {
                            errorMessage = cause.getMessage();
                        }
                    } else {
                        errorMessage = cause.getMessage();
                    }
                    workflow.setStatus(Workflow.WorkflowStatus.FAILED);
                    workflow.setEndTime(LocalDateTime.now());
                    return WorkflowResult.failure(
                            workflow.getWorkflowId(), stepResults,
                            errorMessage, workflow.getStartTime(), workflow.getEndTime());
                }

                // Remove completed steps from execution order
                executionOrder.removeAll(readySteps);
                level++;
            }

            workflow.setStatus(Workflow.WorkflowStatus.COMPLETED);
            workflow.setEndTime(LocalDateTime.now());

            System.out.printf("Workflow '%s' completed in %s%n",
                    workflow.getWorkflowId(),
                    Duration.between(workflow.getStartTime(), workflow.getEndTime()));

            return WorkflowResult.success(
                    workflow.getWorkflowId(), stepResults,
                    workflow.getStartTime(), workflow.getEndTime());

        } catch (Exception e) {
            workflow.setStatus(Workflow.WorkflowStatus.FAILED);
            workflow.setEndTime(LocalDateTime.now());
            return WorkflowResult.failure(
                    workflow.getWorkflowId(), stepResults,
                    e.getMessage(), workflow.getStartTime(), workflow.getEndTime());
        }
    }

    /**
     * Shuts down the executor service.
     */
    public void shutdown() {
        executorService.shutdown();
    }

    /**
     * Demo of the workflow engine with a multi-step data processing pipeline.
     */
    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("      WORKFLOW ENGINE DEMO");
        System.out.println("========================================\n");

        // Build a workflow with dependencies
        // Step 1: Validate Input (no deps)
        // Step 2: Transform Data (depends on Step 1)
        // Step 3: Enrich Data (depends on Step 1)
        // Step 4: Merge Results (depends on Step 2 and Step 3)
        // Step 5: Persist Output (depends on Step 4)

        WorkflowStep validate = new WorkflowStep(
                "validate", "Validate Input",
                data -> {
                    System.out.println("    [Validate] Checking input data...");
                    data.put("validated", true);
                    data.put("recordCount", 100);
                    return data;
                });

        WorkflowStep transform = new WorkflowStep(
                "transform", "Transform Data",
                data -> {
                    System.out.println("    [Transform] Processing " +
                            data.get("recordCount") + " records...");
                    int count = (int) data.get("recordCount");
                    data.put("transformedCount", count);
                    data.put("transformStep", "completed");
                    return data;
                },
                List.of("validate"), 3, Duration.ofSeconds(30));

        WorkflowStep enrich = new WorkflowStep(
                "enrich", "Enrich Data",
                data -> {
                    System.out.println("    [Enrich] Adding metadata...");
                    int count = (int) data.get("recordCount");
                    data.put("enrichedCount", count);
                    data.put("enrichStep", "completed");
                    return data;
                },
                List.of("validate"), 3, Duration.ofSeconds(30));

        WorkflowStep merge = new WorkflowStep(
                "merge", "Merge Results",
                data -> {
                    System.out.println("    [Merge] Combining transformed + enriched data...");
                    int transformed = (int) data.getOrDefault("transformedCount", 0);
                    int enriched = (int) data.getOrDefault("enrichedCount", 0);
                    data.put("mergedCount", Math.min(transformed, enriched));
                    data.put("mergeStep", "completed");
                    return data;
                },
                List.of("transform", "enrich"), 3, Duration.ofSeconds(30));

        WorkflowStep persist = new WorkflowStep(
                "persist", "Persist Output",
                data -> {
                    System.out.println("    [Persist] Saving " +
                            data.get("mergedCount") + " records to database...");
                    data.put("persisted", true);
                    data.put("outputFile", "/data/output.json");
                    return data;
                },
                List.of("merge"), 3, Duration.ofSeconds(30));

        // Assemble workflow
        Workflow workflow = new Workflow("data-pipeline-1", "Data Processing Pipeline");
        workflow.addStep(validate);
        workflow.addStep(transform);
        workflow.addStep(enrich);
        workflow.addStep(merge);
        workflow.addStep(persist);

        // Show execution order
        System.out.println("--- Execution Order ---");
        List<String> order = workflow.getExecutionOrder();
        System.out.println("  " + order);
        System.out.println();

        // Execute
        System.out.println("--- Executing Workflow ---");
        WorkflowEngine engine = new WorkflowEngine();
        WorkflowResult result = engine.execute(workflow);

        // Print results
        System.out.println("\n--- Workflow Result ---");
        System.out.println("  Status: " + result.getStatus());
        System.out.println("  Duration: " + result.getDuration());
        System.out.println("  Step results:");
        result.getStepResults().forEach((key, value) ->
                System.out.printf("    %s: %s%n", key, value));

        System.out.println("\n--- Step Details ---");
        for (WorkflowStep step : workflow.getSteps().values()) {
            System.out.printf("  %s: status=%s, duration=%s%n",
                    step.getName(), step.getStatus(), step.getDuration());
        }

        // Test cycle detection
        System.out.println("\n--- Cycle Detection Test ---");
        Workflow cyclicWf = new Workflow("cyclic", "Cyclic Workflow");
        cyclicWf.addStep(new WorkflowStep("a", "Step A", d -> d, List.of("b"),
                1, Duration.ofSeconds(5)));
        cyclicWf.addStep(new WorkflowStep("b", "Step B", d -> d, List.of("a"),
                1, Duration.ofSeconds(5)));

        try {
            cyclicWf.validate();
            System.out.println("  ERROR: Should have detected cycle!");
        } catch (IllegalStateException e) {
            System.out.println("  Correctly detected cycle: " + e.getMessage());
        }

        // Test missing dependency
        System.out.println("\n--- Missing Dependency Test ---");
        Workflow missingDeps = new Workflow("missing", "Missing Deps Workflow");
        missingDeps.addStep(new WorkflowStep("x", "Step X", d -> d,
                List.of("nonexistent"), 1, Duration.ofSeconds(5)));

        try {
            missingDeps.validate();
            System.out.println("  ERROR: Should have detected missing dependency!");
        } catch (IllegalStateException e) {
            System.out.println("  Correctly detected: " + e.getMessage());
        }

        engine.shutdown();
        System.out.println("\n--- Demo Complete ---");
    }
}
