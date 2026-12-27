package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.repository.TripWithFreeSeats;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TripSearchResponse(
        Long id,
        BusResponse bus,
        RouteResponse route,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        BigDecimal fare,
        long availableSeats) {

    public static TripSearchResponse from(TripWithFreeSeats result) {
        Trip trip = result.getTrip();
        return new TripSearchResponse(
                trip.getId(),
                BusResponse.from(trip.getBus()),
                RouteResponse.from(trip.getRoute()),
                trip.getDepartureTime(),
                trip.getArrivalTime(),
                trip.getFare(),
                result.getFreeSeats());
    }
}
