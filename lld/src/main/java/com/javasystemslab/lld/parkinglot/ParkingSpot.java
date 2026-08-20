package com.javasystemslab.lld.parkinglot;

import java.util.Objects;

/**
 * Represents a single parking spot in the parking lot.
 * Each spot can accommodate a specific vehicle type and tracks its occupancy.
 *
 * <p>Usage example:
 * <pre>{@code
 * ParkingSpot spot = new ParkingSpot(1, Vehicle.VehicleType.CAR);
 * spot.park(new Vehicle("ABC-1234", Vehicle.VehicleType.CAR, "Red"));
 * }</pre>
 */
public class ParkingSpot {

    private final int spotId;
    private final Vehicle.VehicleType vehicleType;
    private boolean isOccupied;
    private Vehicle parkedVehicle;

    /**
     * Constructs a new ParkingSpot.
     *
     * @param spotId      the unique identifier for this spot
     * @param vehicleType the type of vehicle this spot accommodates
     */
    public ParkingSpot(int spotId, Vehicle.VehicleType vehicleType) {
        this.spotId = spotId;
        this.vehicleType = Objects.requireNonNull(vehicleType, "Vehicle type cannot be null");
        this.isOccupied = false;
        this.parkedVehicle = null;
    }

    /**
     * Parks a vehicle in this spot.
     *
     * @param vehicle the vehicle to park
     * @return true if successfully parked, false if spot is already occupied
     * @throws IllegalArgumentException if vehicle type doesn't match spot type
     */
    public boolean park(Vehicle vehicle) {
        if (isOccupied) {
            return false;
        }
        if (!vehicle.getVehicleType().equals(this.vehicleType)) {
            throw new IllegalArgumentException(
                    "Vehicle type %s does not match spot type %s"
                            .formatted(vehicle.getVehicleType(), this.vehicleType));
        }
        this.parkedVehicle = vehicle;
        this.isOccupied = true;
        return true;
    }

    /**
     * Removes the vehicle from this spot.
     *
     * @return the previously parked vehicle, or null if spot was empty
     */
    public Vehicle unpark() {
        if (!isOccupied) {
            return null;
        }
        Vehicle vehicle = this.parkedVehicle;
        this.parkedVehicle = null;
        this.isOccupied = false;
        return vehicle;
    }

    /**
     * Returns the type of vehicle this spot accommodates.
     *
     * @return the vehicle type
     */
    public Vehicle.VehicleType getSpotType() {
        return vehicleType;
    }

    public int getSpotId() {
        return spotId;
    }

    public boolean isOccupied() {
        return isOccupied;
    }

    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ParkingSpot that = (ParkingSpot) o;
        return spotId == that.spotId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(spotId);
    }

    @Override
    public String toString() {
        return "ParkingSpot{id=%d, type=%s, occupied=%b, vehicle=%s}".formatted(
                spotId, vehicleType, isOccupied,
                parkedVehicle != null ? parkedVehicle.getLicensePlate() : "none");
    }
}
