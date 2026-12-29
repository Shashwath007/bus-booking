package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRouteRequest(
        @NotBlank
        @Size(max = 100)
        @Schema(example = "Mangalore")
        String origin,

        @NotBlank
        @Size(max = 100)
        @Schema(example = "Bengaluru")
        String destination) {

    public CreateRouteRequest {
        origin = CityNames.clean(origin);
        destination = CityNames.clean(destination);
    }
}
