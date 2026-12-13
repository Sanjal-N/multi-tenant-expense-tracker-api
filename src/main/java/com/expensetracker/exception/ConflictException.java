package com.expensetracker.exception;

/** Thrown when a request would violate a uniqueness or referential rule (HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
