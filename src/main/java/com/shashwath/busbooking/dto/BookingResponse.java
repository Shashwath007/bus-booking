package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.Booking;
import com.shashwath.busbooking.entity.BookingStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        String reference,
        BookingStatus status,
        String seatNumber,
        TripResponse trip,
        String passengerName,
        String email,
        BigDecimal fare,
        Instant createdAt,
        Instant cancelledAt) {

    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getReference(),
                booking.getStatus(),
                booking.getTripSeat().getSeatNumber(),
                TripResponse.from(booking.getTripSeat().getTrip()),
                booking.getPassengerName(),
                booking.getEmail(),
                booking.getFare(),
                booking.getCreatedAt(),
                booking.getCancelledAt());
    }
}
