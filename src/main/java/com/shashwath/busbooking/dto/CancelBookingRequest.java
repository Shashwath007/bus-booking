package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelBookingRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        @Schema(example = "asha@example.com")
        String email) {

    public CancelBookingRequest {
        email = Emails.clean(email);
    }
}
