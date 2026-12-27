package com.shashwath.busbooking.exception;

/** Thrown when an address names something that does not exist. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
