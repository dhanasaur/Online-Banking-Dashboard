package com.banking.exception;

/**
 * Custom exception for bad request / validation failure scenarios.
 * Returns HTTP 400 when thrown.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
