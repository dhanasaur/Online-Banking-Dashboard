package com.banking.service;

import com.banking.dto.CreateAccountRequest;
import com.banking.exception.AccessDeniedException;
import com.banking.exception.AccountAlreadyClosedException;
import com.banking.exception.AccountLimitExceededException;
import com.banking.exception.BadRequestException;
import com.banking.exception.NonZeroBalanceException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.model.Account;
import com.banking.model.User;
import com.banking.repository.AccountRepository;
import com.banking.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import java.util.List;

/**
 * Service layer for Account management operations.
 * Implements business logic and validations per SRS FR1, FR2, FR3.
 * Enforces role-based access control (RBAC) and ownership checks.
 */
@Service
public class AccountService {

    private static final double INITIAL_BALANCE = 500.00;

    @Value("${accounts.max-per-customer:3}")
    private int maxAccountsPerCustomer;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    /**
     * Reusable ownership check.
     * Returns the account if the caller owns it or is a SYSTEM_ADMIN.
     * Throws 403 Forbidden otherwise.
     *
     * @param accountId The account ID to verify ownership of
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return The account entity
     * @throws AccessDeniedException if the user doesn't own the account and isn't admin
     * @throws ResourceNotFoundException if the account doesn't exist
     */
    public Account verifyAccountOwnership(Long accountId, Long currentUserId, String currentUserRole) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));

        if (!"SYSTEM_ADMIN".equals(currentUserRole) && !account.getUserId().equals(currentUserId)) {
            throw new AccessDeniedException("You do not have permission to access this account.");
        }

        return account;
    }

    /**
     * Reusable ownership check using account number.
     * Returns the account if the caller owns it or is a SYSTEM_ADMIN.
     * Throws 403 Forbidden otherwise.
     */
    public Account verifyAccountOwnershipByNumber(String accountNumber, Long currentUserId, String currentUserRole) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with number: " + accountNumber));

        if (!"SYSTEM_ADMIN".equals(currentUserRole) && !account.getUserId().equals(currentUserId)) {
            throw new AccessDeniedException("You do not have permission to access this account.");
        }

        return account;
    }

    /**
     * Create a new bank account (admin only).
     * Per RBAC: only SYSTEM_ADMIN can create accounts.
     * Initial balance is always $500, ignoring any client-supplied value.
     *
     * @param request The account creation request containing userId, accountNumber, etc.
     * @return The created account
     * @throws BadRequestException if validation fails
     * @throws ResourceNotFoundException if target user doesn't exist
     */
    public Account createAccount(CreateAccountRequest request) {
        if (request.getUserId() == null) {
            throw new BadRequestException("User ID is required.");
        }

        // Validate target user exists
        User targetUser = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + request.getUserId()));

        // Validate unique account number
        if (accountRepository.existsByAccountNumber(request.getAccountNumber())) {
            throw new BadRequestException("Account number already exists. Please use a unique 10-digit account number.");
        }

        // Validate account number format (10 digits)
        if (request.getAccountNumber() == null || !request.getAccountNumber().matches("^\\d{10}$")) {
            throw new BadRequestException("Account number must be exactly 10 digits.");
        }

        // Validate account holder name is not empty
        if (request.getAccountHolderName() == null || request.getAccountHolderName().trim().isEmpty()) {
            throw new BadRequestException("Account holder name must not be empty.");
        }

        // Validate account type
        if (request.getAccountType() == null ||
            (!request.getAccountType().equals("Savings") && !request.getAccountType().equals("Checking"))) {
            throw new BadRequestException("Account type must be either 'Savings' or 'Checking'.");
        }

        Account account = new Account();
        account.setAccountNumber(request.getAccountNumber());
        account.setAccountHolderName(request.getAccountHolderName());
        account.setBalance(INITIAL_BALANCE); // Always $500, server-side enforced
        account.setAccountType(request.getAccountType());
        account.setUserId(request.getUserId());

        return accountRepository.save(account);
    }

    /**
     * Retrieve accounts based on role.
     * CUSTOMER: returns only their own accounts.
     * SYSTEM_ADMIN: returns all accounts.
     *
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return List of accounts
     */
    public List<Account> getAccounts(Long currentUserId, String currentUserRole) {
        if ("SYSTEM_ADMIN".equals(currentUserRole)) {
            return accountRepository.findAll();
        }
        return accountRepository.findByUserId(currentUserId);
    }

    /**
     * Retrieve a single account by its ID with ownership check.
     * CUSTOMER: only their own accounts.
     * SYSTEM_ADMIN: any account.
     *
     * @param accountId The account ID to look up
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return The account
     * @throws ResourceNotFoundException if account not found
     * @throws AccessDeniedException if customer doesn't own the account
     */
    public Account getAccountById(Long accountId, Long currentUserId, String currentUserRole) {
        return verifyAccountOwnership(accountId, currentUserId, currentUserRole);
    }

    /**
     * Create a new bank account self-service for authenticated customer.
     * Enforces MAX_ACCOUNTS_PER_CUSTOMER limit.
     */
    public Account createAccountForSelf(Long callerId, CreateAccountRequest request) {
        long activeAccountsCount = accountRepository.countByUserIdAndStatus(callerId, "ACTIVE");
        if (activeAccountsCount >= maxAccountsPerCustomer) {
            throw new AccountLimitExceededException("Account limit of " + maxAccountsPerCustomer + " accounts reached. Please submit a request via POST /api/account-requests to obtain an overage approval.");
        }
        request.setUserId(callerId);
        return createAccount(request);
    }

    /**
     * Delete an account (admin only, soft close).
     *
     * @param accountId The account ID to delete
     * @throws ResourceNotFoundException if account not found
     */
    @Transactional
    public void deleteAccount(Long accountId) {
        closeAccount(accountId, null, true);
    }

    /**
     * Close an account (soft delete).
     * Enforces ownership, zero balance, and already closed state checks.
     */
    @Transactional
    public void closeAccount(Long accountId, Long callerId, boolean isAdmin) {
        Account account;
        if (isAdmin) {
            account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));
        } else {
            account = verifyAccountOwnership(accountId, callerId, "CUSTOMER");
        }

        if (account.getBalance() != 0.0) {
            throw new NonZeroBalanceException("Cannot close account with a non-zero balance: " + account.getBalance());
        }

        if ("CLOSED".equals(account.getStatus())) {
            throw new AccountAlreadyClosedException("Account is already closed.");
        }

        account.setStatus("CLOSED");
        account.setClosedAt(LocalDateTime.now());
        accountRepository.save(account);
    }
}
