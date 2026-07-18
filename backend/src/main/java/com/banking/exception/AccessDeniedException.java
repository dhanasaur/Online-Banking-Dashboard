package com.banking.exception;

/**
 * Custom exception for authorization/access denied scenarios.
 * Returns HTTP 403 Forbidden when thrown.
 * Used for ownership check failures (e.g., customer trying to access another customer's account).
 */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
