package com.shashwath.busbooking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record CreateBookingRequest(
        @NotBlank
        @Size(max = 36)
        String holdToken,

        @NotBlank
        @Size(max = 100)
        String passengerName,

        @NotBlank
        @Email
        @Size(max = 254)
        String email) {

    public CreateBookingRequest {
        if (passengerName != null) {
            passengerName = passengerName.strip();
        }
        if (email != null) {
            email = email.strip().toLowerCase(Locale.ROOT);
        }
    }
}
