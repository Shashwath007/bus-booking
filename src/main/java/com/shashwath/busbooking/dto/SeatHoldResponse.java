package com.shashwath.busbooking.dto;

import java.time.Instant;

public record SeatHoldResponse(Long tripId, String seatNumber, String holdToken, Instant expiresAt) {
}
