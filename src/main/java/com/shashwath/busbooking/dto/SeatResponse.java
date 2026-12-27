package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.TripSeat;
import java.time.Instant;

// The hold token is left out on purpose, because whoever knows it controls the hold.
public record SeatResponse(String seatNumber, int row, SeatStatus status) {

    public static SeatResponse from(TripSeat seat, Instant now) {
        return new SeatResponse(seat.getSeatNumber(), seat.getSeatRow(), seat.statusAt(now));
    }
}
