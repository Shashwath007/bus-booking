package com.shashwath.busbooking.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public record CreateTripRequest(
        @NotNull
        @Schema(example = "1")
        Long busId,

        @NotNull
        @Schema(example = "1")
        Long routeId,

        // Strict, because otherwise a Z at the end is ignored and a UTC time is stored as an Indian time.
        @NotNull
        @JsonFormat(lenient = OptBoolean.FALSE)
        @Schema(description = "Local Indian time without a time zone", example = "2030-01-15T21:00")
        LocalDateTime departureTime,

        @NotNull
        @JsonFormat(lenient = OptBoolean.FALSE)
        @Schema(description = "Local Indian time without a time zone", example = "2030-01-16T05:30")
        LocalDateTime arrivalTime,

        @NotNull
        @Positive
        @Digits(integer = 6, fraction = 2, message = "must have at most 6 digits and 2 decimals")
        @Schema(example = "850")
        BigDecimal fare) {

    // A timetable has no seconds.
    public CreateTripRequest {
        departureTime = toFullMinute(departureTime);
        arrivalTime = toFullMinute(arrivalTime);
    }

    private static LocalDateTime toFullMinute(LocalDateTime time) {
        return time == null ? null : time.truncatedTo(ChronoUnit.MINUTES);
    }
}
