package com.banking.dto;

import java.time.LocalDateTime;

/**
 * DTO for account responses.
 * Hides userId from customer-facing responses to prevent user ID enumeration.
 * Admin-facing responses include userId.
 */
public class AccountResponse {

    private Long accountId;
    private String accountNumber;
    private String accountHolderName;
    private Double balance;
    private String accountType;
    private LocalDateTime createdDate;
    private Long userId; // Included for admin responses; null for customer responses
    private String status;
    private LocalDateTime closedAt;

    public AccountResponse() {}

    /**
     * Build a customer-facing response (without userId).
     */
    public static AccountResponse forCustomer(Long accountId, String accountNumber,
                                               String accountHolderName, Double balance,
                                               String accountType, LocalDateTime createdDate,
                                               String status, LocalDateTime closedAt) {
        AccountResponse response = new AccountResponse();
        response.accountId = accountId;
        response.accountNumber = accountNumber;
        response.accountHolderName = accountHolderName;
        response.balance = balance;
        response.accountType = accountType;
        response.createdDate = createdDate;
        response.status = status;
        response.closedAt = closedAt;
        response.userId = null;
        return response;
    }

    /**
     * Build an admin-facing response (with userId).
     */
    public static AccountResponse forAdmin(Long accountId, String accountNumber,
                                            String accountHolderName, Double balance,
                                            String accountType, LocalDateTime createdDate,
                                            String status, LocalDateTime closedAt,
                                            Long userId) {
        AccountResponse response = forCustomer(accountId, accountNumber, accountHolderName,
                                                balance, accountType, createdDate, status, closedAt);
        response.userId = userId;
        return response;
    }

    // Getters and Setters
    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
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

    public Double getBalance() {
        return balance;
    }

    public void setBalance(Double balance) {
        this.balance = balance;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }
}
