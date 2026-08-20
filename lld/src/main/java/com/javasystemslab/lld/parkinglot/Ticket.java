package com.javasystemslab.lld.parkinglot;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a parking ticket issued when a vehicle enters the parking lot.
 * Tracks entry/exit times and calculates parking fees.
 *
 * <p>Usage example:
 * <pre>{@code
 * Ticket ticket = new Ticket(vehicle, parkingSpot);
 * ticket.setExitTime(LocalDateTime.now());
 * double fee = ticket.calculateFee(5.0);
 * }</pre>
 */
public class Ticket {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String ticketId;
    private final Vehicle vehicle;
    private final ParkingSpot parkingSpot;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;

    /**
     * Creates a new ticket with the current time as entry time.
     *
     * @param vehicle     the vehicle this ticket is for
     * @param parkingSpot the spot where the vehicle is parked
     */
    public Ticket(Vehicle vehicle, ParkingSpot parkingSpot) {
        this.vehicle = Objects.requireNonNull(vehicle, "Vehicle cannot be null");
        this.parkingSpot = Objects.requireNonNull(parkingSpot, "Parking spot cannot be null");
        this.ticketId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.entryTime = LocalDateTime.now();
        this.exitTime = null;
    }

    /**
     * Creates a ticket with specified entry time (for testing purposes).
     *
     * @param vehicle     the vehicle this ticket is for
     * @param parkingSpot the spot where the vehicle is parked
     * @param entryTime   the entry time to use
     */
    public Ticket(Vehicle vehicle, ParkingSpot parkingSpot, LocalDateTime entryTime) {
        this.vehicle = Objects.requireNonNull(vehicle, "Vehicle cannot be null");
        this.parkingSpot = Objects.requireNonNull(parkingSpot, "Parking spot cannot be null");
        this.ticketId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.entryTime = Objects.requireNonNull(entryTime, "Entry time cannot be null");
        this.exitTime = null;
    }

    /**
     * Calculates the parking fee with a simple hourly rate.
     * Minimum charge is for 1 hour.
     *
     * @param ratePerHour the cost per hour of parking
     * @return the calculated fee, rounded to 2 decimal places
     * @throws IllegalStateException if exit time has not been set
     */
    public double calculateFee(double ratePerHour) {
        if (exitTime == null) {
            throw new IllegalStateException("Exit time not set. Call setExitTime() first.");
        }
        Duration duration = Duration.between(entryTime, exitTime);
        long totalMinutes = duration.toMinutes();
        double hours = Math.max(1, Math.ceil(totalMinutes / 60.0));
        return Math.round(hours * ratePerHour * 100.0) / 100.0;
    }

    /**
     * Calculates the parking fee based on duration and rate.
     *
     * @param ratePerHour the fee per hour expressed as a Duration cost
     *                    (e.g. Duration.ofSeconds(5) means $5 per hour)
     * @return the calculated fee, rounded to 2 decimal places
     * @throws IllegalStateException if exit time has not been set
     */
    public double calculateFee(Duration ratePerHour) {
        if (exitTime == null) {
            throw new IllegalStateException("Exit time not set. Call setExitTime() first.");
        }
        Duration duration = Duration.between(entryTime, exitTime);
        long totalMinutes = duration.toMinutes();
        double hours = Math.max(1, Math.ceil(totalMinutes / 60.0));
        double fee = hours * ratePerHour.toSeconds();
        return Math.round(fee * 100.0) / 100.0;
    }

    /**
     * Returns the duration the vehicle has been parked.
     *
     * @return the duration from entry to exit (or to now if still parked)
     */
    public Duration getParkingDuration() {
        LocalDateTime end = exitTime != null ? exitTime : LocalDateTime.now();
        return Duration.between(entryTime, end);
    }

    public String getTicketId() {
        return ticketId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public ParkingSpot getParkingSpot() {
        return parkingSpot;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public void setExitTime(LocalDateTime exitTime) {
        if (this.exitTime != null) {
            throw new IllegalStateException("Exit time already set");
        }
        this.exitTime = Objects.requireNonNull(exitTime, "Exit time cannot be null");
    }

    public boolean isActive() {
        return exitTime == null;
    }

    @Override
    public String toString() {
        return "Ticket{id='%s', vehicle=%s, spot=%d, entry=%s, exit=%s}".formatted(
                ticketId,
                vehicle.getLicensePlate(),
                parkingSpot.getSpotId(),
                entryTime.format(FORMATTER),
                exitTime != null ? exitTime.format(FORMATTER) : "active");
    }

    /**
     * Demo of the Ticket class.
     */
    public static void main(String[] args) {
        System.out.println("=== Parking Ticket Demo ===\n");

        Vehicle car = new Vehicle("KA-01-AB-1234", Vehicle.VehicleType.CAR, "Blue");
        ParkingSpot spot = new ParkingSpot(1, Vehicle.VehicleType.CAR);
        spot.park(car);

        Ticket ticket = new Ticket(car, spot);
        System.out.println("Ticket issued: " + ticket);

        // Simulate 3 hours of parking
        LocalDateTime exitTime = ticket.getEntryTime().plusHours(3);
        ticket.setExitTime(exitTime);

        double feeHourly = ticket.calculateFee(5.0);
        System.out.println("Parking duration: " + ticket.getParkingDuration());
        System.out.println("Fee ($5/hr): $" + feeHourly);

        double feeDuration = ticket.calculateFee(Duration.ofSeconds(3));
        System.out.println("Fee (Duration-based $3/hr): $" + feeDuration);
        System.out.println("Ticket active: " + ticket.isActive());
    }
}
