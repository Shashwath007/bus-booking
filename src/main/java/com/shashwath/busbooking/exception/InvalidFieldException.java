package com.shashwath.busbooking.exception;

/** Thrown when a field breaks a rule that an annotation on that field alone cannot check. */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
