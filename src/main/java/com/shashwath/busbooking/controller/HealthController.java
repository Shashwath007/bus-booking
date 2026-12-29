package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Health")
@RestController
public class HealthController {

    @Operation(summary = "Shows whether the application is running")
    @GetMapping("/api/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "bus-booking");
    }
}
