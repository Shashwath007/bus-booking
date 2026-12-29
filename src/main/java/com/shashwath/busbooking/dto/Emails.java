package com.shashwath.busbooking.dto;

import java.util.Locale;

final class Emails {

    private Emails() {
    }

    // Null stays null, so that validation reports it.
    static String clean(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
