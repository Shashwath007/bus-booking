package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.service.SeatHoldService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trips/{tripId}/seats/{seatNumber}/hold")
public class SeatHoldController {

    private final SeatHoldService seatHoldService;

    public SeatHoldController(SeatHoldService seatHoldService) {
        this.seatHoldService = seatHoldService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SeatHoldResponse hold(@PathVariable Long tripId, @PathVariable String seatNumber) {
        return seatHoldService.hold(tripId, seatNumber);
    }
}
