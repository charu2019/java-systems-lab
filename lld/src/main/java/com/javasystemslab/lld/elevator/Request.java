package com.javasystemslab.lld.elevator;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents an elevator request with source, destination, and direction.
 *
 * <p>Usage example:
 * <pre>{@code
 * Request req = new Request(1, 10, Direction.UP);
 * }</pre>
 */
public final class Request {

    private final int sourceFloor;
    private final int destinationFloor;
    private final Direction direction;
    private final LocalDateTime timestamp;
    private boolean completed;

    /**
     * Creates a new elevator request.
     *
     * @param sourceFloor      the floor where the request originates
     * @param destinationFloor the target floor
     * @param direction        the direction of travel
     */
    public Request(int sourceFloor, int destinationFloor, Direction direction) {
        this.sourceFloor = sourceFloor;
        this.destinationFloor = destinationFloor;
        this.direction = Objects.requireNonNull(direction, "Direction cannot be null");
        this.timestamp = LocalDateTime.now();
        this.completed = false;
        if (sourceFloor == destinationFloor) {
            throw new IllegalArgumentException("Source and destination floors must differ");
        }
    }

    public int getSourceFloor() {
        return sourceFloor;
    }

    public int getDestinationFloor() {
        return destinationFloor;
    }

    public Direction getDirection() {
        return direction;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void markCompleted() {
        this.completed = true;
    }

    /**
     * Returns the direction from a given floor towards the destination.
     *
     * @param currentFloor the current floor
     * @return the direction needed to reach the destination
     */
    public Direction directionFrom(int currentFloor) {
        if (destinationFloor > currentFloor) return Direction.UP;
        if (destinationFloor < currentFloor) return Direction.DOWN;
        return Direction.IDLE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Request request = (Request) o;
        return sourceFloor == request.sourceFloor
                && destinationFloor == request.destinationFloor
                && direction == request.direction;
    }

    @Override
    public int hashCode() {
        return Objects.hash(sourceFloor, destinationFloor, direction);
    }

    @Override
    public String toString() {
        return "Request{from=%d -> to=%d, dir=%s, time=%s}".formatted(
                sourceFloor, destinationFloor, direction,
                timestamp.toLocalTime().withNano(0));
    }
}
