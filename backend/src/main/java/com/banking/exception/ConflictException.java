package com.banking.exception;

/**
 * Custom exception representing business rules/state conflicts.
 * Returns HTTP 409 when thrown.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
