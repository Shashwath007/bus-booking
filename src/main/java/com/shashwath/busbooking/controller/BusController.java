package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CreateBusRequest;
import com.shashwath.busbooking.service.BusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Buses")
@RestController
@RequestMapping("/api/buses")
public class BusController {

    private final BusService busService;

    public BusController(BusService busService) {
        this.busService = busService;
    }

    @Operation(summary = "Creates a bus")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BusResponse create(@Valid @RequestBody CreateBusRequest request) {
        return busService.create(request);
    }

    @Operation(summary = "Lists all buses")
    @GetMapping
    public List<BusResponse> list() {
        return busService.list();
    }
}
