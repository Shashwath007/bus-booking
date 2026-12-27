package com.shashwath.busbooking.exception;

/** Thrown when a valid request conflicts with the current data. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
