package com.shashwath.busbooking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record BookingHistoryRequest(
        @NotBlank
        @Size(max = 8)
        String reference,

        @NotBlank
        @Email
        @Size(max = 254)
        String email) {

    public BookingHistoryRequest {
        if (reference != null) {
            reference = reference.strip().toUpperCase(Locale.ROOT);
        }
        email = Emails.clean(email);
    }
}
