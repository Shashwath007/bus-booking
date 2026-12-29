package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.service.SeatHoldService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Seat holds")
@RestController
@RequestMapping("/api/trips/{tripId}/seats/{seatNumber}/hold")
public class SeatHoldController {

    private final SeatHoldService seatHoldService;

    public SeatHoldController(SeatHoldService seatHoldService) {
        this.seatHoldService = seatHoldService;
    }

    @Operation(summary = "Holds a seat for a few minutes")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SeatHoldResponse hold(@PathVariable Long tripId, @PathVariable String seatNumber) {
        return seatHoldService.hold(tripId, seatNumber);
    }

    // The token is not part of the address, because addresses end up in logs and in the browser history.
    @Operation(summary = "Gives a held seat back early")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long tripId, @PathVariable String seatNumber,
            @RequestHeader("Hold-Token") String holdToken) {
        seatHoldService.release(tripId, seatNumber, holdToken);
    }
}
