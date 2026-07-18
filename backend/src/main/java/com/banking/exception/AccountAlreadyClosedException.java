package com.banking.exception;

/**
 * Exception thrown when attempting to perform operations on or close an already closed account.
 */
public class AccountAlreadyClosedException extends ConflictException {
    public AccountAlreadyClosedException(String message) {
        super(message);
    }
}
