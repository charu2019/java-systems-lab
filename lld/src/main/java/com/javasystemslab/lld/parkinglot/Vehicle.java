package com.javasystemslab.lld.parkinglot;

import java.util.Objects;

/**
 * Represents a vehicle that can be parked in the parking lot.
 * Each vehicle is uniquely identified by its license plate.
 *
 * <p>Usage example:
 * <pre>{@code
 * Vehicle car = new Vehicle("ABC-1234", VehicleType.CAR, "Red");
 * }</pre>
 */
public final class Vehicle {

    /**
     * Types of vehicles supported by the parking lot.
     */
    public enum VehicleType {
        CAR, TRUCK, MOTORCYCLE, BUS;

        /**
         * Returns the number of standard parking spots this vehicle type occupies.
         */
        public int getSpotCount() {
            return switch (this) {
                case MOTORCYCLE -> 1;
                case CAR -> 1;
                case TRUCK -> 2;
                case BUS -> 3;
            };
        }
    }

    private final String licensePlate;
    private final VehicleType vehicleType;
    private final String color;

    /**
     * Constructs a new Vehicle.
     *
     * @param licensePlate the unique license plate identifier
     * @param vehicleType  the type of vehicle
     * @param color        the color of the vehicle
     * @throws IllegalArgumentException if licensePlate is null or blank
     */
    public Vehicle(String licensePlate, VehicleType vehicleType, String color) {
        if (licensePlate == null || licensePlate.isBlank()) {
            throw new IllegalArgumentException("License plate cannot be null or blank");
        }
        this.licensePlate = licensePlate.strip();
        this.vehicleType = Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
        this.color = color != null ? color.strip() : "Unknown";
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public String getColor() {
        return color;
    }

    /**
     * Two vehicles are equal if they share the same license plate.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Vehicle vehicle = (Vehicle) o;
        return licensePlate.equals(vehicle.licensePlate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(licensePlate);
    }

    @Override
    public String toString() {
        return "Vehicle{licensePlate='%s', type=%s, color='%s'}".formatted(
                licensePlate, vehicleType, color);
    }
}
