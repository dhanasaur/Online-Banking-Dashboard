package com.banking.exception;

/**
 * Exception thrown when a user attempts to submit a request when they already have a PENDING request.
 */
public class AccountRequestAlreadyPendingException extends ConflictException {
    public AccountRequestAlreadyPendingException(String message) {
        super(message);
    }
}
