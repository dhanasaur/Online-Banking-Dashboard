package com.banking.controller;
import com.banking.dto.AccountResponse;
import com.banking.dto.CreateAccountRequest;
import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.model.User;
import com.banking.repository.UserRepository;
import com.banking.service.AccountService;
import com.banking.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.banking.exception.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * REST Controller for Account management operations.
 * Enforces RBAC:
 * - POST /api/accounts       → Customer: self-create (up to cap); Admin: create for any user
 * - GET  /api/accounts       → Customer: own accounts; Admin: all accounts
 * - GET  /api/accounts/{id}  → Customer: only if owned; Admin: any account
 * - DELETE /api/accounts/{id} → Customer: own account (soft close); Admin: any account (soft close)
 * - GET  /api/accounts/{id}/audit → Paginated audit for a single account
 * - GET  /api/accounts/audit     → Aggregate audit for all of caller's accounts (customer)
 */
@RestController
@RequestMapping("/api/accounts")
@CrossOrigin(origins = "*")
@Tag(name = "Accounts", description = "Bank account management with role-based access control")
public class AccountController {

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private UserRepository userRepository;

    /**
     * Create a new bank account.
     * CUSTOMER: Self-creates (userId taken from JWT). Subject to MAX_ACCOUNTS_PER_CUSTOMER cap.
     * SYSTEM_ADMIN: Creates for any user (requires userId in body), bypasses cap.
     */
    @PostMapping
    @Operation(summary = "Create a new account",
               description = "CUSTOMER: self-creates (userId from JWT, subject to cap). " +
                             "SYSTEM_ADMIN: creates for any user (requires userId in body, bypasses cap).")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Account created successfully"),
        @ApiResponse(responseCode = "400", description = "Validation failed"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Target user not found"),
        @ApiResponse(responseCode = "409", description = "Account limit reached (customer)")
    })
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request,
                                                          Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account createdAccount;

        if ("SYSTEM_ADMIN".equals(ctx.role)) {
            // Admin path: requires userId in body, bypasses cap
            createdAccount = accountService.createAccount(request);
        } else {
            // Customer path: userId from JWT, enforces cap
            createdAccount = accountService.createAccountForSelf(ctx.userId, request);
        }

        boolean isAdmin = "SYSTEM_ADMIN".equals(ctx.role);
        AccountResponse response = isAdmin
                ? AccountResponse.forAdmin(
                    createdAccount.getAccountId(), createdAccount.getAccountNumber(),
                    createdAccount.getAccountHolderName(), createdAccount.getBalance(),
                    createdAccount.getAccountType(), createdAccount.getCreatedDate(),
                    createdAccount.getStatus(), createdAccount.getClosedAt(),
                    createdAccount.getUserId())
                : AccountResponse.forCustomer(
                    createdAccount.getAccountId(), createdAccount.getAccountNumber(),
                    createdAccount.getAccountHolderName(), createdAccount.getBalance(),
                    createdAccount.getAccountType(), createdAccount.getCreatedDate(),
                    createdAccount.getStatus(), createdAccount.getClosedAt());

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Retrieve accounts based on caller's role.
     * Admin: returns all accounts in the system.
     */
    @GetMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "List accounts (Admin only)",
               description = "SYSTEM_ADMIN: returns all accounts in the system.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Not authenticated"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<List<AccountResponse>> getAllAccounts(Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        List<Account> accounts = accountService.getAccounts(ctx.userId, ctx.role);

        boolean isAdmin = "SYSTEM_ADMIN".equals(ctx.role);
        List<AccountResponse> responses = accounts.stream()
                .map(a -> AccountResponse.forAdmin(a.getAccountId(), a.getAccountNumber(),
                            a.getAccountHolderName(), a.getBalance(), a.getAccountType(),
                            a.getCreatedDate(), a.getStatus(), a.getClosedAt(), a.getUserId()))
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * Retrieve all accounts belonging to the authenticated customer.
     */
    @GetMapping("/me")
    @Operation(summary = "Get calling user's accounts",
               description = "Returns a list of all accounts owned by the authenticated caller.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Not authenticated")
    })
    public ResponseEntity<List<AccountResponse>> getMyAccounts(Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        List<Account> accounts = accountService.getAccounts(ctx.userId, "CUSTOMER");

        List<AccountResponse> responses = accounts.stream()
                .map(a -> AccountResponse.forCustomer(a.getAccountId(), a.getAccountNumber(),
                            a.getAccountHolderName(), a.getBalance(), a.getAccountType(),
                            a.getCreatedDate(), a.getStatus(), a.getClosedAt()))
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * Retrieve a single account details by account number.
     */
    @GetMapping("/me/{accountNumber}")
    @Operation(summary = "Get account details by account number",
               description = "Returns detailed account information for a specific account belonging to the caller.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Account retrieved successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the account owner"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<AccountResponse> getMyAccountByNumber(@PathVariable String accountNumber,
                                                                 Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account account = accountService.verifyAccountOwnershipByNumber(accountNumber, ctx.userId, ctx.role);

        AccountResponse response = AccountResponse.forCustomer(account.getAccountId(), account.getAccountNumber(),
                account.getAccountHolderName(), account.getBalance(), account.getAccountType(),
                account.getCreatedDate(), account.getStatus(), account.getClosedAt());

        return ResponseEntity.ok(response);
    }

    /**
     * Close (soft-delete) an account by account number.
     */
    @DeleteMapping("/me/{accountNumber}")
    @Operation(summary = "Close an account by account number (soft delete)",
               description = "Closes a bank account (soft delete). Requires zero balance.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Account closed successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the account owner"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "409", description = "Balance is not zero, or account already closed")
    })
    public ResponseEntity<Void> deleteMyAccount(@PathVariable String accountNumber,
                                                Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account account = accountService.verifyAccountOwnershipByNumber(accountNumber, ctx.userId, ctx.role);
        accountService.closeAccount(account.getAccountId(), ctx.userId, false);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get aggregate balance summary for the authenticated user.
     */
    @GetMapping("/me/balance")
    @Operation(summary = "Get user balances summary",
               description = "Returns total balance and lists of balances for the calling user's accounts.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Balances summary retrieved")
    })
    public ResponseEntity<Map<String, Object>> getMyBalances(Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        List<Account> accounts = accountService.getAccounts(ctx.userId, "CUSTOMER");
        double totalBalance = accounts.stream().mapToDouble(Account::getBalance).sum();
        List<Map<String, Object>> accountBalances = accounts.stream()
                .map(a -> Map.of(
                    "accountNumber", (Object) a.getAccountNumber(),
                    "accountType", (Object) a.getAccountType(),
                    "balance", (Object) a.getBalance()
                ))
                .toList();
        return ResponseEntity.ok(Map.of(
            "totalBalance", totalBalance,
            "accounts", accountBalances
        ));
    }

    /**
     * Get profile info for the authenticated user.
     */
    @GetMapping("/me/profile")
    @Operation(summary = "Get caller profile information",
               description = "Returns profile details of the authenticated caller.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Profile retrieved")
    })
    public ResponseEntity<Map<String, Object>> getMyProfile(Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        User user = userRepository.findById(ctx.userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + ctx.userId));
        return ResponseEntity.ok(Map.of(
            "userId", user.getId(),
            "username", user.getUsername(),
            "role", user.getRole()
        ));
    }

    /**
     * Retrieve a single account by ID with ownership check (Admin only).
     */
    @GetMapping("/{accountId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Get account details (Admin only)",
               description = "SYSTEM_ADMIN: returns any account details.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Account retrieved successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<AccountResponse> getAccountById(@PathVariable Long accountId,
                                                           Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account account = accountService.getAccountById(accountId, ctx.userId, ctx.role);

        AccountResponse response = AccountResponse.forAdmin(account.getAccountId(), account.getAccountNumber(),
                account.getAccountHolderName(), account.getBalance(), account.getAccountType(),
                account.getCreatedDate(), account.getStatus(), account.getClosedAt(), account.getUserId());

        return ResponseEntity.ok(response);
    }

    /**
     * Close (soft-delete) an account by ID (Admin only).
     */
    @DeleteMapping("/{accountId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Close an account (soft delete) (Admin only)",
               description = "Closes any bank account. Requires zero balance.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Account closed successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "409", description = "Balance is not zero, or account already closed")
    })
    public ResponseEntity<Void> deleteAccount(@PathVariable Long accountId,
                                               Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        accountService.closeAccount(accountId, ctx.userId, true);
        return ResponseEntity.noContent().build();
    }

    /**
     * Paginated audit log for a single account (Admin only).
     */
    @GetMapping("/{accountId}/audit")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Get audit log for a single account (Admin only)",
               description = "SYSTEM_ADMIN: returns audit log for any account.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Audit log retrieved"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<Page<Transaction>> getAccountAudit(
            @PathVariable Long accountId,
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Start date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @Parameter(description = "End date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @Parameter(description = "Transaction type filter") @RequestParam(required = false) String transactionType,
            Authentication authentication) {

        UserContext ctx = resolveUser(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionDate"));
        Page<Transaction> audit = transactionService.getAuditForAccount(accountId, pageable, startDate, endDate, transactionType);
        return ResponseEntity.ok(audit);
    }

    /**
     * Aggregate audit log across all accounts (Admin only).
     */
    @GetMapping("/audit")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Aggregate audit log (Admin only)",
               description = "Returns a paginated audit trail across all accounts in the system.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Audit log retrieved"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<Page<Transaction>> getAggregateAudit(
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Filter by account ID") @RequestParam(required = false) Long accountId,
            @Parameter(description = "Start date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @Parameter(description = "End date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @Parameter(description = "Transaction type filter") @RequestParam(required = false) String transactionType,
            Authentication authentication) {

        UserContext ctx = resolveUser(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionDate"));
        Page<Transaction> audit = transactionService.getAuditForUser(ctx.userId, pageable, accountId, startDate, endDate, transactionType);
        return ResponseEntity.ok(audit);
    }

    /**
     * Helper to resolve the authenticated user's ID and role from the Authentication object.
     */
    private UserContext resolveUser(Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return new UserContext(user.getId(), user.getRole());
    }

    /**
     * Simple record to hold resolved user context.
     */
    private record UserContext(Long userId, String role) {}
}
