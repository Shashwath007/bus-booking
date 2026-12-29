package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record TripSearchRequest(
        @NotBlank
        @Size(max = 100)
        @Schema(example = "Mangalore")
        String from,

        @NotBlank
        @Size(max = 100)
        @Schema(example = "Bengaluru")
        String to,

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        @Schema(example = "2030-01-15")
        LocalDate date) {

    public TripSearchRequest {
        from = CityNames.clean(from);
        to = CityNames.clean(to);
    }
}
