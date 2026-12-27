package com.shashwath.busbooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record TripSearchRequest(
        @NotBlank
        @Size(max = 100)
        String from,

        @NotBlank
        @Size(max = 100)
        String to,

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate date) {

    public TripSearchRequest {
        from = CityNames.clean(from);
        to = CityNames.clean(to);
    }
}
