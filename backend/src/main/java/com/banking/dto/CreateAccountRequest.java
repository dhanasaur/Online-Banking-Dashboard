package com.banking.dto;

import jakarta.validation.constraints.*;

/**
 * DTO for admin-initiated account creation requests.
 * Admin must specify the target userId; balance is server-side fixed at $500.
 */
public class CreateAccountRequest {

    private Long userId;

    @NotBlank(message = "Account number is required")
    @Pattern(regexp = "^\\d{10}$", message = "Account number must be exactly 10 digits")
    private String accountNumber;

    @NotBlank(message = "Account holder name is required")
    private String accountHolderName;

    @NotBlank(message = "Account type is required")
    @Pattern(regexp = "^(Savings|Checking)$", message = "Account type must be either 'Savings' or 'Checking'")
    private String accountType;

    // Getters and Setters
    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getAccountHolderName() {
        return accountHolderName;
    }

    public void setAccountHolderName(String accountHolderName) {
        this.accountHolderName = accountHolderName;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }
}
