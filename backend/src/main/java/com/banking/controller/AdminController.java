package com.banking.controller;

import com.banking.model.Transaction;
import com.banking.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * REST Controller for Admin-only operations.
 * All endpoints require SYSTEM_ADMIN role.
 * 
 * Endpoints:
 * - GET /api/admin/transactions → Paginated list of all transactions system-wide with filters
 */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin", description = "System administration endpoints (SYSTEM_ADMIN only)")
public class AdminController {

    @Autowired
    private TransactionService transactionService;

    /**
     * Retrieve all transactions system-wide with optional filters.
     * Supports pagination and filtering by userId, accountId, date range, and transaction type.
     */
    @GetMapping("/transactions")
    @Operation(summary = "Get all transactions (Admin only)",
               description = "Returns a paginated list of all transactions in the system. " +
                             "Supports optional filters by userId, accountId, date range, and transaction type.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Transactions retrieved successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied — admin role required")
    })
    public ResponseEntity<Page<Transaction>> getAllTransactions(
            @Parameter(description = "Page number (0-based)")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "20") int size,

            @Parameter(description = "Filter by user ID")
            @RequestParam(required = false) Long userId,

            @Parameter(description = "Filter by account ID")
            @RequestParam(required = false) Long accountId,

            @Parameter(description = "Filter by start date (ISO format: yyyy-MM-dd'T'HH:mm:ss)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,

            @Parameter(description = "Filter by end date (ISO format: yyyy-MM-dd'T'HH:mm:ss)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,

            @Parameter(description = "Filter by transaction type (DEPOSIT, WITHDRAWAL, TRANSFER_OUT, TRANSFER_IN)")
            @RequestParam(required = false) String transactionType) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionDate"));
        Page<Transaction> transactions = transactionService.getAllTransactions(
                pageable, userId, accountId, startDate, endDate, transactionType);

        return ResponseEntity.ok(transactions);
    }
}
