package com.javasystemslab.lld.elevator;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Optional;

/**
 * Represents an elevator that services floor requests.
 * Uses SCAN algorithm internally for movement decisions.
 *
 * <p>Usage example:
 * <pre>{@code
 * Elevator elevator = new Elevator(1, 1, 10);
 * elevator.addRequest(new Request(1, 10, Direction.UP));
 * elevator.move();
 * }</pre>
 */
public class Elevator {

    private final int elevatorId;
    private volatile int currentFloor;
    private volatile Direction direction;
    private final ConcurrentLinkedQueue<Request> requests;
    private final int maxCapacity;
    private final int minFloor;
    private final int maxFloor;
    private volatile boolean running;

    /**
     * Creates a new Elevator.
     *
     * @param elevatorId  unique identifier for this elevator
     * @param startFloor  the floor where the elevator starts
     * @param maxCapacity maximum number of passengers
     */
    public Elevator(int elevatorId, int startFloor, int maxCapacity) {
        this(elevatorId, startFloor, maxCapacity, 1, 20);
    }

    /**
     * Creates a new Elevator with floor range specification.
     *
     * @param elevatorId  unique identifier
     * @param startFloor  starting floor
     * @param maxCapacity max passengers
     * @param minFloor    lowest floor in building
     * @param maxFloor    highest floor in building
     */
    public Elevator(int elevatorId, int startFloor, int maxCapacity,
                    int minFloor, int maxFloor) {
        this.elevatorId = elevatorId;
        this.currentFloor = startFloor;
        this.direction = Direction.IDLE;
        this.requests = new ConcurrentLinkedQueue<>();
        this.maxCapacity = maxCapacity;
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
        this.running = false;
    }

    /**
     * Adds a request to this elevator's queue.
     *
     * @param request the elevator request
     * @return true if added, false if at capacity
     */
    public boolean addRequest(Request request) {
        if (requests.size() >= maxCapacity) {
            return false;
        }
        requests.add(request);
        if (direction == Direction.IDLE) {
            direction = request.directionFrom(currentFloor);
        }
        return true;
    }

    /**
     * Simulates one step of elevator movement.
     * Processes the next request in the queue.
     */
    public synchronized void move() {
        if (requests.isEmpty()) {
            direction = Direction.IDLE;
            return;
        }

        // Find the best request to service next (SCAN-like)
        Optional<Request> nextRequest = selectNextRequest();

        if (nextRequest.isEmpty()) {
            direction = Direction.IDLE;
            return;
        }

        Request req = nextRequest.get();
        Direction moveDir = req.directionFrom(currentFloor);

        if (moveDir != Direction.IDLE) {
            direction = moveDir;
            currentFloor += (direction == Direction.UP) ? 1 : -1;
            System.out.printf("  Elevator %d: Floor %d (%s)%n",
                    elevatorId, currentFloor, direction);
        }

        // Check if we've reached any request's source or destination
        if (currentFloor == req.getSourceFloor() && !req.isCompleted()) {
            System.out.printf("  Elevator %d: Picked up request at floor %d -> %d%n",
                    elevatorId, req.getSourceFloor(), req.getDestinationFloor());
        }

        if (currentFloor == req.getDestinationFloor()) {
            req.markCompleted();
            System.out.printf("  Elevator %d: Arrived at floor %d (completed)%n",
                    elevatorId, currentFloor);
            requests.remove(req);
        }
    }

    /**
     * Selects the next request using a SCAN-like algorithm.
     * Prioritizes requests in the current direction of travel.
     */
    private Optional<Request> selectNextRequest() {
        return requests.stream()
                .filter(r -> !r.isCompleted())
                .min(Comparator.comparingInt((Request r) -> {
                    // Prioritize requests in current direction
                    Direction reqDir = r.directionFrom(currentFloor);
                    if (reqDir == direction) return 0;
                    if (direction == Direction.IDLE) return 1;
                    return 2;
                }).thenComparingInt(r -> {
                    // Then by distance from current floor
                    if (direction == Direction.UP || direction == Direction.IDLE) {
                        return Math.abs(r.getSourceFloor() - currentFloor);
                    }
                    return Math.abs(currentFloor - r.getSourceFloor());
                }));
    }

    /**
     * Processes all queued requests until the elevator is idle.
     */
    public void processAllRequests() {
        running = true;
        System.out.printf("Elevator %d starting from floor %d with %d requests%n",
                elevatorId, currentFloor, requests.size());

        int maxIterations = Math.abs(maxFloor - minFloor) * requests.size() * 2 + 10;
        int iterations = 0;

        while (!requests.isEmpty() && iterations < maxIterations) {
            move();
            iterations++;
        }

        direction = Direction.IDLE;
        running = false;
        System.out.printf("Elevator %d: All requests processed. Now idle at floor %d%n",
                elevatorId, currentFloor);
    }

    public int getElevatorId() {
        return elevatorId;
    }

    public int getCurrentFloor() {
        return currentFloor;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getQueueSize() {
        return requests.size();
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Returns the estimated number of floors to travel for the next request.
     *
     * @return distance to next request, or 0 if idle
     */
    public int getDistanceToNextRequest() {
        Optional<Request> next = selectNextRequest();
        return next.map(r -> Math.abs(r.getSourceFloor() - currentFloor)).orElse(0);
    }

    @Override
    public String toString() {
        return "Elevator{id=%d, floor=%d, dir=%s, queue=%d/%d}".formatted(
                elevatorId, currentFloor, direction, requests.size(), maxCapacity);
    }
}
