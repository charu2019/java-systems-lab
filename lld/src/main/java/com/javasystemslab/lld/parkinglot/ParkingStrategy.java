package com.javasystemslab.lld.parkinglot;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Strategy pattern interface for selecting a parking spot.
 * Implementations define different algorithms for finding the best available spot.
 */
@FunctionalInterface
public interface ParkingStrategy {

    /**
     * Finds an available parking spot for the given vehicle type.
     *
     * @param spots      the list of available parking spots
     * @param vehicleType the type of vehicle needing a spot
     * @return an Optional containing the selected spot, or empty if none available
     */
    Optional<ParkingSpot> findSpot(List<ParkingSpot> spots, Vehicle.VehicleType vehicleType);

    /**
     * Strategy that picks the nearest available spot by lowest spot ID.
     * This is typically used to minimize walking distance from the entrance.
     */
    ParkingStrategy NEAREST_ENTRANCE = (spots, vehicleType) ->
            spots.stream()
                    .filter(s -> !s.isOccupied())
                    .filter(s -> s.getSpotType().equals(vehicleType))
                    .min(Comparator.comparingInt(ParkingSpot::getSpotId));

    /**
     * Strategy that picks a random available spot.
     * This distributes wear evenly across all spots.
     */
    ParkingStrategy RANDOM_SPOT = (spots, vehicleType) -> {
        List<ParkingSpot> available = spots.stream()
                .filter(s -> !s.isOccupied())
                .filter(s -> s.getSpotType().equals(vehicleType))
                .toList();
        if (available.isEmpty()) {
            return Optional.empty();
        }
        int index = ThreadLocalRandom.current().nextInt(available.size());
        return Optional.of(available.get(index));
    };
}
