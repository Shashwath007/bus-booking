package com.shashwath.busbooking.dto;

import java.util.List;

public record SeatMapResponse(TripResponse trip, List<SeatResponse> seats) {
}
