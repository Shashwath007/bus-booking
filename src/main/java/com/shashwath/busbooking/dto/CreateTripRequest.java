package com.shashwath.busbooking.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public record CreateTripRequest(
        @NotNull
        Long busId,

        @NotNull
        Long routeId,

        // Strict, because otherwise a Z at the end is ignored and a UTC time is stored as an Indian time.
        @NotNull
        @JsonFormat(lenient = OptBoolean.FALSE)
        LocalDateTime departureTime,

        @NotNull
        @JsonFormat(lenient = OptBoolean.FALSE)
        LocalDateTime arrivalTime,

        @NotNull
        @Positive
        @Digits(integer = 6, fraction = 2, message = "must have at most 6 digits and 2 decimals")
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
