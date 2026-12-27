package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.TripSeat;

public record SeatResponse(String seatNumber, int row, SeatStatus status) {

    public static SeatResponse from(TripSeat seat) {
        return new SeatResponse(seat.getSeatNumber(), seat.getSeatRow(), seat.getStatus());
    }
}
