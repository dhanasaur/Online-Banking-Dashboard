package com.banking.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

/**
 * Transaction entity representing a financial transaction in the system.
 * Maps to the 'transaction' table in the MySQL database.
 * 
 * Per SRS Section 3.4 / Section 5:
 * - transactionId: Primary key (Long, auto-generated)
 * - accountId: Foreign key referencing Account table
 * - amount: DOUBLE (must be > 0)
 * - transactionType: VARCHAR ("DEPOSIT", "WITHDRAWAL", "TRANSFER")
 * - description: VARCHAR
 * - transactionDate: DATETIME (auto-set)
 * - recipientAccountId: Long (nullable, FK referencing Account table)
 */

@Entity
@Table(name = "transaction")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long transactionId;

    @Column(nullable = false)
    @NotNull(message = "Account ID is required")
    private Long accountId;

    @Column(nullable = false)
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private Double amount;

    @Column(nullable = false)
    @NotBlank(message = "Transaction type is required")
    @Pattern(regexp = "^(DEPOSIT|WITHDRAWAL|TRANSFER|TRANSFER_IN|TRANSFER_OUT)$", message = "Transaction type must be DEPOSIT, WITHDRAWAL, TRANSFER, TRANSFER_IN, or TRANSFER_OUT")
    private String transactionType;

    @Column
    private String description;

    @Column(nullable = false, updatable = false)
    private LocalDateTime transactionDate;

    @Column
    private Long recipientAccountId;

    @Column(name = "balance_after")
    private Double balanceAfter;

    @PrePersist
    protected void onCreate() {
        this.transactionDate = LocalDateTime.now();
    }

    // Default constructor
    public Transaction() {}

    // Getters and Setters
    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) { 
          this.transactionId = transactionId; 
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDateTime transactionDate) {
        this.transactionDate = transactionDate;
    }

    public Long getRecipientAccountId() {
        return recipientAccountId;
    }

    public void setRecipientAccountId(Long recipientAccountId) {
        this.recipientAccountId = recipientAccountId;
    }

    public Double getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(Double balanceAfter) {
        this.balanceAfter = balanceAfter;
    }
}
