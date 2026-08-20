package com.javasystemslab.lld.elevator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Controls multiple elevators and dispatches requests using shortest-queue or SCAN algorithm.
 * Manages the lifecycle of elevator operations.
 *
 * <p>Usage example:
 * <pre>{@code
 * ElevatorController controller = new ElevatorController(3, 1, 10);
 * controller.requestElevator(5, Direction.UP);
 * controller.startAll();
 * }</pre>
 */
public class ElevatorController {

    private final List<Elevator> elevators;
    private final int minFloor;
    private final int maxFloor;
    private ExecutorService executorService;

    /**
     * Creates an ElevatorController with the specified number of elevators.
     *
     * @param numElevators number of elevators to manage
     * @param minFloor     lowest floor in the building
     * @param maxFloor     highest floor in the building
     */
    public ElevatorController(int numElevators, int minFloor, int maxFloor) {
        this.elevators = new ArrayList<>();
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;

        int startFloor = (minFloor + maxFloor) / 2;
        for (int i = 1; i <= numElevators; i++) {
            elevators.add(new Elevator(i, startFloor, 10, minFloor, maxFloor));
        }
    }

    /**
     * Requests an elevator at the given floor going in the specified direction.
     * Uses shortest-queue strategy to dispatch the best elevator.
     *
     * @param floor     the floor requesting the elevator
     * @param direction the desired direction
     */
    public void requestElevator(int floor, Direction direction) {
        Request request = new Request(floor, floor, direction); // pickup request
        dispatchElevator(request);
    }

    /**
     * Dispatches an elevator to service a request.
     * Uses shortest-queue strategy: picks the elevator with fewest pending requests.
     * Falls back to nearest-elevator if queues are equal.
     *
     * @param request the elevator request
     */
    public void dispatchElevator(Request request) {
        Optional<Elevator> bestElevator = getBestElevator(request);

        if (bestElevator.isEmpty()) {
            System.out.println("No elevator available for request: " + request);
            return;
        }

        Elevator elevator = bestElevator.get();
        elevator.addRequest(request);
        System.out.printf("Dispatched Elevator %d (floor %d, %d queued) for: %s%n",
                elevator.getElevatorId(),
                elevator.getCurrentFloor(),
                elevator.getQueueSize(),
                request);
    }

    /**
     * Finds the nearest elevator to a given floor using SCAN algorithm.
     * Considers direction compatibility and distance.
     *
     * @param floor the floor to find an elevator for
     * @return the nearest elevator, or empty if none available
     */
    public Optional<Elevator> getNearestElevator(int floor) {
        return elevators.stream()
                .min(Comparator.comparingInt((Elevator e) -> {
                    // Prefer idle elevators
                    if (e.getDirection() == Direction.IDLE) return 0;
                    // Prefer elevators moving towards us
                    boolean movingTowards = (e.getDirection() == Direction.UP
                            && e.getCurrentFloor() <= floor)
                            || (e.getDirection() == Direction.DOWN
                            && e.getCurrentFloor() >= floor);
                    return movingTowards ? 1 : 2;
                }).thenComparingInt(e -> Math.abs(e.getCurrentFloor() - floor)));
    }

    /**
     * Gets the best elevator using shortest-queue strategy with SCAN fallback.
     */
    private Optional<Elevator> getBestElevator(Request request) {
        return elevators.stream()
                .min(Comparator.comparingInt(Elevator::getQueueSize)
                        .thenComparingInt(e -> Math.abs(e.getCurrentFloor()
                                - request.getSourceFloor())));
    }

    /**
     * Starts all elevators in separate threads.
     */
    public void startAll() {
        executorService = Executors.newFixedThreadPool(elevators.size());
        for (Elevator elevator : elevators) {
            executorService.submit(() -> {
                while (!Thread.currentThread().isInterrupted()) {
                    if (elevator.getQueueSize() > 0) {
                        elevator.move();
                    }
                    try {
                        Thread.sleep(500); // Simulate movement delay
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            });
        }
    }

    /**
     * Stops all elevators gracefully.
     */
    public void stopAll() {
        if (executorService != null) {
            executorService.shutdownNow();
            try {
                executorService.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Simulates all elevator movements step-by-step (non-threaded).
     * Useful for demo purposes.
     */
    public void simulateAllSteps(int maxSteps) {
        for (int step = 0; step < maxSteps; step++) {
            boolean anyActive = false;
            for (Elevator elevator : elevators) {
                if (elevator.getQueueSize() > 0) {
                    elevator.move();
                    anyActive = true;
                }
            }
            if (!anyActive) break;
        }
    }

    public List<Elevator> getElevators() {
        return List.copyOf(elevators);
    }

    /**
     * Returns the current status of all elevators.
     *
     * @return formatted status string
     */
    public String getStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Elevator Controller Status ===\n");
        sb.append("Building floors: ").append(minFloor)
                .append(" - ").append(maxFloor).append("\n");
        for (Elevator e : elevators) {
            sb.append("  ").append(e).append("\n");
        }
        return sb.toString();
    }

    /**
     * Demo of the elevator system.
     */
    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("     ELEVATOR SYSTEM DEMO");
        System.out.println("========================================\n");

        ElevatorController controller = new ElevatorController(3, 1, 10);

        System.out.println("--- Initial Status ---");
        System.out.println(controller.getStatus());

        // Request elevators from different floors
        System.out.println("--- Requesting Elevators ---");
        controller.requestElevator(3, Direction.UP);
        controller.requestElevator(7, Direction.DOWN);
        controller.requestElevator(1, Direction.UP);
        controller.requestElevator(5, Direction.DOWN);

        System.out.println("\n--- After Dispatch ---");
        System.out.println(controller.getStatus());

        // Simulate movement
        System.out.println("--- Simulating Elevator Movement ---");
        controller.simulateAllSteps(30);

        System.out.println("\n--- Final Status ---");
        System.out.println(controller.getStatus());
    }
}
