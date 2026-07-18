package com.banking.dto;

/**
 * DTO for customer submitting an account overage request.
 */
public class AccountRequestSubmitDTO {

    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
