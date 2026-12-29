package com.shashwath.busbooking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelBookingRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email) {

    public CancelBookingRequest {
        email = Emails.clean(email);
    }
}
