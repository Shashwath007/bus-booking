package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

// The limits match the database, so that a bad value gives a 400 and not a database error.
public record CreateBusRequest(
        @NotBlank
        @Size(max = 20)
        @Pattern(regexp = "[A-Z0-9]*", message = "must contain only letters and digits")
        @Schema(example = "KA19AB1234")
        String registrationNumber,

        @NotBlank
        @Size(max = 100)
        @Schema(example = "Coastal Express")
        String name,

        @NotNull
        @Min(1)
        @Max(15)
        @Schema(example = "10")
        Integer seatRows) {

    public CreateBusRequest {
        if (registrationNumber != null) {
            registrationNumber = registrationNumber.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        }
        if (name != null) {
            name = name.strip();
        }
    }
}
