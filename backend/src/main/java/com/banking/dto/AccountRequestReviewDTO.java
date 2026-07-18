package com.banking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * DTO for admin reviewing (approve/deny) an account overage request.
 * On approval, account details are required.
 */
public class AccountRequestReviewDTO {

    @NotBlank(message = "Status is required (APPROVED or DENIED)")
    @Pattern(regexp = "^(APPROVED|DENIED)$", message = "Status must be either 'APPROVED' or 'DENIED'")
    private String status;

    private String adminNote;

    // Account details — required only on approval
    private String accountNumber;
    private String accountHolderName;
    private String accountType;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAdminNote() {
        return adminNote;
    }

    public void setAdminNote(String adminNote) {
        this.adminNote = adminNote;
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
