package com.javasystemslab.lld.elevator;

/**
 * Represents the direction of elevator movement.
 */
public enum Direction {
    /** Elevator is moving upward. */
    UP,
    /** Elevator is moving downward. */
    DOWN,
    /** Elevator is stationary. */
    IDLE;

    /**
     * Returns the opposite direction.
     *
     * @return UP if currently DOWN, DOWN if currently UP, IDLE otherwise
     */
    public Direction opposite() {
        return switch (this) {
            case UP -> DOWN;
            case DOWN -> UP;
            case IDLE -> IDLE;
        };
    }
}
