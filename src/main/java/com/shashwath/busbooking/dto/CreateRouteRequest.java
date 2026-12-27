package com.shashwath.busbooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRouteRequest(
        @NotBlank
        @Size(max = 100)
        String origin,

        @NotBlank
        @Size(max = 100)
        String destination) {

    public CreateRouteRequest {
        origin = cleanSpaces(origin);
        destination = cleanSpaces(destination);
    }

    private static String cleanSpaces(String city) {
        return city == null ? null : city.strip().replaceAll("\\s+", " ");
    }
}
