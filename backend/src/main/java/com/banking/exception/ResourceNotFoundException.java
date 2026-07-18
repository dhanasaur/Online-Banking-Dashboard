package com.banking.exception;

/**
 * Custom exception for resource not found scenarios.
 * Returns HTTP 404 when thrown.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
