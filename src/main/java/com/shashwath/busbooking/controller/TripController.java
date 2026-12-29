package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.SeatMapResponse;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.dto.TripSearchRequest;
import com.shashwath.busbooking.dto.TripSearchResponse;
import com.shashwath.busbooking.service.TripService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Trips")
@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @Operation(summary = "Creates a trip with all its seats")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse create(@Valid @RequestBody CreateTripRequest request) {
        return tripService.create(request);
    }

    @Operation(summary = "Searches trips by cities and date")
    @GetMapping
    public List<TripSearchResponse> search(@Valid @ParameterObject @ModelAttribute TripSearchRequest request) {
        return tripService.search(request);
    }

    @Operation(summary = "Shows a trip with all its seats")
    @GetMapping("/{tripId}/seats")
    public SeatMapResponse seatMap(@PathVariable Long tripId) {
        return tripService.seatMap(tripId);
    }
}
