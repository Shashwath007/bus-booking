package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.Trip;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TripResponse(
        Long id,
        BusResponse bus,
        RouteResponse route,
        LocalDateTime departureTime,
        LocalDateTime arrivalTime,
        BigDecimal fare) {

    public static TripResponse from(Trip trip) {
        return new TripResponse(
                trip.getId(),
                BusResponse.from(trip.getBus()),
                RouteResponse.from(trip.getRoute()),
                trip.getDepartureTime(),
                trip.getArrivalTime(),
                trip.getFare());
    }
}
