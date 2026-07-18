package com.banking.exception;

/**
 * Exception thrown when attempting to close an account with a non-zero balance.
 */
public class NonZeroBalanceException extends ConflictException {
    public NonZeroBalanceException(String message) {
        super(message);
    }
}
