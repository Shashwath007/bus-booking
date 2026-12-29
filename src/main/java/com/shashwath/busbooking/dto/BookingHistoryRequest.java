package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record BookingHistoryRequest(
        @NotBlank
        @Size(max = 8)
        @Schema(example = "K7MPX2RD")
        String reference,

        @NotBlank
        @Email
        @Size(max = 254)
        @Schema(example = "asha@example.com")
        String email) {

    public BookingHistoryRequest {
        if (reference != null) {
            reference = reference.strip().toUpperCase(Locale.ROOT);
        }
        email = Emails.clean(email);
    }
}
