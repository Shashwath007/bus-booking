package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBookingRequest(
        @NotBlank
        @Size(max = 36)
        @Schema(example = "3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35")
        String holdToken,

        @NotBlank
        @Size(max = 100)
        @Schema(example = "Asha Rao")
        String passengerName,

        @NotBlank
        @Email
        @Size(max = 254)
        @Schema(example = "asha@example.com")
        String email) {

    public CreateBookingRequest {
        if (passengerName != null) {
            passengerName = passengerName.strip();
        }
        email = Emails.clean(email);
    }
}
