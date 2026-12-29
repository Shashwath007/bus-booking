package com.shashwath.busbooking.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class BookingReferenceGenerator {

    // Letters and digits that are easily confused, such as O and 0, are left out.
    private static final String CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 8;

    // References must not be guessable.
    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder reference = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            reference.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }
        return reference.toString();
    }
}
