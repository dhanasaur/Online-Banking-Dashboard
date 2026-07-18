package com.banking.controller;

import com.banking.dto.DepositRequest;
import com.banking.dto.TransferRequest;
import com.banking.dto.WithdrawRequest;
import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.model.User;
import com.banking.repository.UserRepository;
import com.banking.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.ArrayList;
import org.springframework.security.access.prepost.PreAuthorize;
import com.banking.service.AccountService;

/**
 * REST Controller for Transaction management operations.
 * Enforces RBAC ownership checks:
 * - CUSTOMER: can only operate on accounts they own
 * - SYSTEM_ADMIN: can operate on any account (on behalf of customers)
 * 
 * Endpoints:
 * - POST /api/transactions/deposit              → Deposit funds (FR4)
 * - POST /api/transactions/withdraw             → Withdraw funds (FR5)
 * - POST /api/transactions/transfer             → Transfer funds (FR6)
 * - GET  /api/transactions/account/{accountId}  → Transaction history (FR7)
 */

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(origins = "*")
@Tag(name = "Transactions", description = "Financial transactions with role-based access control")
public class TransactionController {
    @Autowired
    private TransactionService transactionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountService accountService;

    /**
     * FR4: Deposit funds into an account.
     * CUSTOMER: only their own accounts.
     * SYSTEM_ADMIN: any account.
     */

    @PostMapping("/deposit")
    @Operation(summary = "Deposit funds",
               description = "CUSTOMER: can deposit only into their own accounts. " +
                             "SYSTEM_ADMIN: can deposit into any account on behalf of a customer.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Deposit successful"),
        @ApiResponse(responseCode = "400", description = "Invalid amount or validation failed"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the account owner"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<Account> deposit(@Valid @RequestBody DepositRequest request,
                                            Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account updatedAccount = transactionService.deposit(request, ctx.userId, ctx.role);
        return new ResponseEntity<>(updatedAccount, HttpStatus.OK);
    }

    /**
     * FR5: Withdraw funds from an account.
     * CUSTOMER: only their own accounts.
     * SYSTEM_ADMIN: any account.
     */
    @PostMapping("/withdraw")
    @Operation(summary = "Withdraw funds",
               description = "CUSTOMER: can withdraw only from their own accounts. " +
                             "SYSTEM_ADMIN: can withdraw from any account on behalf of a customer.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Withdrawal successful"),
        @ApiResponse(responseCode = "400", description = "Insufficient funds or validation failed"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the account owner"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<Account> withdraw(@Valid @RequestBody WithdrawRequest request,
                                             Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account updatedAccount = transactionService.withdraw(request, ctx.userId, ctx.role);
        return new ResponseEntity<>(updatedAccount, HttpStatus.OK);
    }

    /**
     * FR6: Transfer funds between accounts.
     * CUSTOMER: fromAccountId must be owned by caller; toAccountId can be any existing account.
     * SYSTEM_ADMIN: no restriction on either side.
     */
    
    @PostMapping("/transfer")
    @Operation(summary = "Transfer funds",
               description = "CUSTOMER: source account (fromAccountId) must be owned by the caller; " +
                             "destination can be any existing account. " +
                             "SYSTEM_ADMIN: no ownership restriction on either side.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Transfer successful"),
        @ApiResponse(responseCode = "400", description = "Insufficient funds, same account, or validation failed"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the source account owner"),
        @ApiResponse(responseCode = "404", description = "Source or destination account not found")
    })
    public ResponseEntity<Account> transfer(@Valid @RequestBody TransferRequest request,
                                             Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        Account updatedAccount = transactionService.transfer(request, ctx.userId, ctx.role);
        return new ResponseEntity<>(updatedAccount, HttpStatus.OK);
    }

    /**
     * Get transaction history for the caller.
     */
    @GetMapping("/me")
    @Operation(summary = "Get transaction history for the caller",
               description = "Returns transactions for the calling user. Optionally filtered by accountNumber.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Transactions retrieved successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied — not the owner")
    })
    public ResponseEntity<List<Transaction>> getMyTransactions(
            @RequestParam(required = false) String accountNumber,
            Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        if (accountNumber != null && !accountNumber.isBlank()) {
            Account account = accountService.verifyAccountOwnershipByNumber(accountNumber, ctx.userId, ctx.role);
            List<Transaction> transactions = transactionService.getTransactionsByAccountId(
                    account.getAccountId(), ctx.userId, ctx.role);
            return ResponseEntity.ok(transactions);
        } else {
            List<Account> accounts = accountService.getAccounts(ctx.userId, "CUSTOMER");
            List<Long> accountIds = accounts.stream().map(Account::getAccountId).toList();
            List<Transaction> allTx = new ArrayList<>();
            for (Long accId : accountIds) {
                allTx.addAll(transactionService.getTransactionsByAccountId(accId, ctx.userId, "CUSTOMER"));
            }
            allTx.sort((t1, t2) -> t2.getTransactionDate().compareTo(t1.getTransactionDate()));
            return ResponseEntity.ok(allTx);
        }
    }

    /**
     * FR7: Retrieve transaction history for an account (Admin only).
     */
    @GetMapping("/account/{accountId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Get transaction history (Admin only)",
               description = "SYSTEM_ADMIN: returns transactions for any account.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Transactions retrieved successfully"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<List<Transaction>> getTransactionsByAccountId(@PathVariable Long accountId,
                                                                         Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        List<Transaction> transactions = transactionService.getTransactionsByAccountId(
                accountId, ctx.userId, ctx.role);
        return new ResponseEntity<>(transactions, HttpStatus.OK);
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
