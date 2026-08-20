package com.javasystemslab.lld.parkinglot;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Singleton parking lot that manages multiple floors of parking spots.
 * Thread-safe implementation using concurrent data structures.
 *
 * <p>Usage example:
 * <pre>{@code
 * ParkingLot lot = ParkingLot.getInstance();
 * lot.addFloor(1, 10, 20, 5, 2);
 * Ticket ticket = lot.parkVehicle(vehicle);
 * lot.unparkVehicle(ticket.getTicketId());
 * }</pre>
 */
public final class ParkingLot {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static volatile ParkingLot instance;

    private final Map<Integer, List<ParkingSpot>> floors;
    private final Map<String, Ticket> activeTickets;
    private final Map<String, Vehicle> vehicleRegistry;
    private final AtomicInteger spotIdGenerator;
    private ParkingStrategy parkingStrategy;
    private final double ratePerHour;

    private ParkingLot(double ratePerHour) {
        this.floors = new ConcurrentHashMap<>();
        this.activeTickets = new ConcurrentHashMap<>();
        this.vehicleRegistry = new ConcurrentHashMap<>();
        this.spotIdGenerator = new AtomicInteger(1);
        this.parkingStrategy = ParkingStrategy.NEAREST_ENTRANCE;
        this.ratePerHour = ratePerHour;
    }

    /**
     * Returns the singleton instance of the parking lot.
     *
     * @return the ParkingLot instance
     */
    public static ParkingLot getInstance() {
        return getInstance(5.0);
    }

    /**
     * Returns the singleton instance with specified hourly rate.
     *
     * @param ratePerHour the parking fee per hour
     * @return the ParkingLot instance
     */
    public static ParkingLot getInstance(double ratePerHour) {
        if (instance == null) {
            synchronized (ParkingLot.class) {
                if (instance == null) {
                    instance = new ParkingLot(ratePerHour);
                }
            }
        }
        return instance;
    }

    /**
     * Resets the singleton (for testing purposes only).
     */
    public static synchronized void reset() {
        instance = null;
    }

    /**
     * Adds a new floor with the specified number of spots per vehicle type.
     *
     * @param floorNumber  the floor number
     * @param carSpots     number of car spots
     * @param truckSpots   number of truck spots
     * @param motoSpots    number of motorcycle spots
     * @param busSpots     number of bus spots
     */
    public void addFloor(int floorNumber, int carSpots, int truckSpots,
                         int motoSpots, int busSpots) {
        List<ParkingSpot> spots = new ArrayList<>();
        for (int i = 0; i < carSpots; i++) {
            spots.add(new ParkingSpot(spotIdGenerator.getAndIncrement(),
                    Vehicle.VehicleType.CAR));
        }
        for (int i = 0; i < truckSpots; i++) {
            spots.add(new ParkingSpot(spotIdGenerator.getAndIncrement(),
                    Vehicle.VehicleType.TRUCK));
        }
        for (int i = 0; i < motoSpots; i++) {
            spots.add(new ParkingSpot(spotIdGenerator.getAndIncrement(),
                    Vehicle.VehicleType.MOTORCYCLE));
        }
        for (int i = 0; i < busSpots; i++) {
            spots.add(new ParkingSpot(spotIdGenerator.getAndIncrement(),
                    Vehicle.VehicleType.BUS));
        }
        floors.put(floorNumber, spots);
        System.out.println("Floor %d added with %d total spots".formatted(
                floorNumber, spots.size()));
    }

    /**
     * Removes a floor and frees all its spots.
     *
     * @param floorNumber the floor to remove
     * @return true if floor existed and was removed
     */
    public boolean removeFloor(int floorNumber) {
        List<ParkingSpot> removed = floors.remove(floorNumber);
        if (removed != null) {
            // Free any parked vehicles on this floor
            for (ParkingSpot spot : removed) {
                if (spot.isOccupied()) {
                    Vehicle v = spot.unpark();
                    if (v != null) {
                        vehicleRegistry.remove(v.getLicensePlate());
                    }
                }
            }
            System.out.println("Floor %d removed (%d spots freed)".formatted(
                    floorNumber, removed.size()));
            return true;
        }
        return false;
    }

    /**
     * Parks a vehicle using the configured parking strategy.
     *
     * @param vehicle the vehicle to park
     * @return a Ticket if successful, empty otherwise
     */
    public Optional<Ticket> parkVehicle(Vehicle vehicle) {
        if (vehicle == null) {
            return Optional.empty();
        }
        // Check if vehicle is already parked
        if (vehicleRegistry.containsKey(vehicle.getLicensePlate())) {
            System.out.println("Vehicle %s is already parked".formatted(
                    vehicle.getLicensePlate()));
            return Optional.empty();
        }

        // Collect all available spots across all floors
        List<ParkingSpot> allSpots = floors.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList());

        Optional<ParkingSpot> spotOpt = parkingStrategy.findSpot(allSpots,
                vehicle.getVehicleType());

        if (spotOpt.isEmpty()) {
            System.out.println("No available spot for %s (%s)".formatted(
                    vehicle.getLicensePlate(), vehicle.getVehicleType()));
            return Optional.empty();
        }

        ParkingSpot spot = spotOpt.get();
        spot.park(vehicle);
        vehicleRegistry.put(vehicle.getLicensePlate(), vehicle);
        Ticket ticket = new Ticket(vehicle, spot);
        activeTickets.put(ticket.getTicketId(), ticket);

        System.out.println("Vehicle %s parked at spot %d [Ticket: %s]".formatted(
                vehicle.getLicensePlate(), spot.getSpotId(), ticket.getTicketId()));
        return Optional.of(ticket);
    }

    /**
     * Unparks a vehicle by ticket ID and calculates the fee.
     *
     * @param ticketId the ticket ID
     * @return the parking fee, or -1 if ticket not found
     */
    public double unparkVehicle(String ticketId) {
        Ticket ticket = activeTickets.remove(ticketId);
        if (ticket == null) {
            System.out.println("Invalid ticket: " + ticketId);
            return -1;
        }

        ticket.setExitTime(LocalDateTime.now());
        double fee = ticket.calculateFee(ratePerHour);

        ParkingSpot spot = ticket.getParkingSpot();
        spot.unpark();
        vehicleRegistry.remove(ticket.getVehicle().getLicensePlate());

        System.out.printf("Vehicle %s unparked from spot %d. Duration: %s. Fee: $%.2f%n",
                ticket.getVehicle().getLicensePlate(),
                spot.getSpotId(),
                ticket.getParkingDuration(),
                fee);
        return fee;
    }

    /**
     * Returns available spot counts by vehicle type across all floors.
     *
     * @return map of vehicle type to count of available spots
     */
    public Map<Vehicle.VehicleType, Long> getAvailableSpots() {
        Map<Vehicle.VehicleType, Long> available = new LinkedHashMap<>();
        for (Vehicle.VehicleType type : Vehicle.VehicleType.values()) {
            long count = floors.values().stream()
                    .flatMap(List::stream)
                    .filter(s -> s.getSpotType().equals(type) && !s.isOccupied())
                    .count();
            available.put(type, count);
        }
        return available;
    }

    /**
     * Returns the current status of all floors and spots.
     *
     * @return a formatted status string
     */
    public String getStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Parking Lot Status ===\n");
        sb.append("Active tickets: ").append(activeTickets.size()).append("\n");

        for (var entry : floors.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            int floorNum = entry.getKey();
            List<ParkingSpot> spots = entry.getValue();
            long occupied = spots.stream().filter(ParkingSpot::isOccupied).count();
            sb.append("Floor %d: %d/%d occupied%n".formatted(
                    floorNum, occupied, spots.size()));

            for (Vehicle.VehicleType type : Vehicle.VehicleType.values()) {
                long typeTotal = spots.stream()
                        .filter(s -> s.getSpotType().equals(type)).count();
                long typeOccupied = spots.stream()
                        .filter(s -> s.getSpotType().equals(type) && s.isOccupied()).count();
                if (typeTotal > 0) {
                    sb.append("  %s: %d/%d occupied%n".formatted(
                            type, typeOccupied, typeTotal));
                }
            }
        }

        sb.append("Available: ").append(getAvailableSpots()).append("\n");
        return sb.toString();
    }

    public void setParkingStrategy(ParkingStrategy strategy) {
        this.parkingStrategy = strategy;
    }

    public ParkingStrategy getParkingStrategy() {
        return parkingStrategy;
    }

    public Map<String, Ticket> getActiveTickets() {
        return Collections.unmodifiableMap(activeTickets);
    }

    /**
     * Full demo of the parking lot system.
     */
    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("     PARKING LOT SYSTEM DEMO");
        System.out.println("========================================\n");

        // Reset singleton for clean demo
        ParkingLot.reset();
        ParkingLot lot = ParkingLot.getInstance(5.0);

        // Add floors
        System.out.println("--- Adding Floors ---");
        lot.addFloor(1, 10, 5, 5, 2);  // Floor 1: 10 car, 5 truck, 5 moto, 2 bus
        lot.addFloor(2, 15, 5, 8, 3);  // Floor 2: 15 car, 5 truck, 8 moto, 3 bus
        lot.addFloor(3, 20, 8, 10, 4); // Floor 3: 20 car, 8 truck, 10 moto, 4 bus
        System.out.println();

        // Create vehicles
        Vehicle car1 = new Vehicle("KA-01-AB-1234", Vehicle.VehicleType.CAR, "Blue");
        Vehicle car2 = new Vehicle("KA-02-CD-5678", Vehicle.VehicleType.CAR, "Red");
        Vehicle car3 = new Vehicle("KA-03-EF-9012", Vehicle.VehicleType.CAR, "White");
        Vehicle truck1 = new Vehicle("MH-01-GH-3456", Vehicle.VehicleType.TRUCK, "Green");
        Vehicle moto1 = new Vehicle("DL-01-IJ-7890", Vehicle.VehicleType.MOTORCYCLE, "Black");
        Vehicle bus1 = new Vehicle("TN-01-KL-1122", Vehicle.VehicleType.BUS, "Yellow");
        Vehicle car4 = new Vehicle("KA-04-MN-3344", Vehicle.VehicleType.CAR, "Silver");

        // Park vehicles
        System.out.println("--- Parking Vehicles ---");
        Ticket t1 = lot.parkVehicle(car1).orElse(null);
        Ticket t2 = lot.parkVehicle(car2).orElse(null);
        Ticket t3 = lot.parkVehicle(car3).orElse(null);
        Ticket t4 = lot.parkVehicle(truck1).orElse(null);
        Ticket t5 = lot.parkVehicle(moto1).orElse(null);
        Ticket t6 = lot.parkVehicle(bus1).orElse(null);
        System.out.println();

        // Print status
        System.out.println(lot.getStatus());

        // Try to park duplicate
        System.out.println("--- Duplicate Parking Attempt ---");
        lot.parkVehicle(car1);
        System.out.println();

        // Switch to random strategy
        System.out.println("--- Switching to Random Strategy ---");
        lot.setParkingStrategy(ParkingStrategy.RANDOM_SPOT);
        Ticket t7 = lot.parkVehicle(car4).orElse(null);
        System.out.println();

        // Unpark vehicles
        System.out.println("--- Unparking Vehicles ---");
        if (t1 != null) lot.unparkVehicle(t1.getTicketId());
        if (t4 != null) lot.unparkVehicle(t4.getTicketId());
        if (t5 != null) lot.unparkVehicle(t5.getTicketId());
        System.out.println();

        // Final status
        System.out.println(lot.getStatus());

        // Remove a floor
        System.out.println("--- Removing Floor 3 ---");
        lot.removeFloor(3);
        System.out.println();

        // Final status after floor removal
        System.out.println(lot.getStatus());
    }
}
