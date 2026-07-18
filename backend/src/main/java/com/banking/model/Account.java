package com.banking.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

/**
 * Account entity representing a bank account in the system.
 * Maps to the 'account' table in the MySQL database.
 * 
 * Per SRS Section 3.4 / Section 5:
 * - accountId: Primary key (Long, auto-generated)
 * - accountNumber: VARCHAR (10-digit, unique)
 * - accountHolderName: VARCHAR (not empty)
 * - balance: DOUBLE (min 500.00)
 * - accountType: VARCHAR ("Savings" or "Checking")
 * - createdDate: DATETIME (auto-set)
 */

@Entity
@Table(name = "account", indexes = {
    @Index(name = "idx_accounts_user_id", columnList = "user_id"),
    @Index(name = "idx_accounts_status", columnList = "status")
})
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long accountId;

    @Column(nullable = false, unique = true, length = 10)
    @NotBlank(message = "Account number is required")
    @Pattern(regexp = "^\\d{10}$", message = "Account number must be exactly 10 digits")
    private String accountNumber;

    @Column(nullable = false)
    @NotBlank(message = "Account holder name is required")
    private String accountHolderName;

    @Column(nullable = false)
    @NotNull(message = "Balance is required")
    @DecimalMin(value = "500.00", message = "Initial balance must be at least 500.00")
    private Double balance;

    @Column(nullable = false)
    @NotBlank(message = "Account type is required")
    @Pattern(regexp = "^(Savings|Checking)$", message = "Account type must be either 'Savings' or 'Checking'")
    private String accountType;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private String status = "ACTIVE"; // ACTIVE | CLOSED

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @PrePersist
    protected void onCreate() {
        this.createdDate = LocalDateTime.now();
        if (this.status == null) {
            this.status = "ACTIVE";
        }
    }

    // Default constructor
    public Account() {}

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
