package com.banking.exception;

/**
 * Exception thrown when a customer exceeds their allowed number of active accounts.
 */
public class AccountLimitExceededException extends ConflictException {
    public AccountLimitExceededException(String message) {
        super(message);
    }
}
