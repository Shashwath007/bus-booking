package com.shashwath.busbooking.dto;

import com.shashwath.busbooking.entity.Bus;

public record BusResponse(Long id, String registrationNumber, String name, int seatRows, int totalSeats) {

    public static BusResponse from(Bus bus) {
        return new BusResponse(
                bus.getId(), bus.getRegistrationNumber(), bus.getName(), bus.getSeatRows(), bus.getTotalSeats());
    }
}
