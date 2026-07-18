package com.banking.service;

import com.banking.dto.DepositRequest;
import com.banking.dto.TransferRequest;
import com.banking.dto.WithdrawRequest;
import com.banking.exception.AccessDeniedException;
import com.banking.exception.AccountAlreadyClosedException;
import com.banking.exception.BadRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service layer for Transaction management operations.
 * Implements business logic for deposits (FR4), withdrawals (FR5),
 * transfers (FR6), and transaction history (FR7).
 * 
 * Ensures data consistency and atomicity (FR11) using @Transactional.
 * Handles insufficient funds gracefully (FR12).
 * Enforces RBAC ownership checks for CUSTOMER role; SYSTEM_ADMIN bypasses.
 */
@Service
public class TransactionService {

    private static final double MINIMUM_BALANCE = 500.00;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AccountService accountService;

    /**
     * Process a deposit transaction.
     * Per FR4:
     * - Validate amount > 0
     * - Ensure accountId exists
     * - CUSTOMER: must own the account; SYSTEM_ADMIN: any account
     * - Increase account balance
     * - Create DEPOSIT transaction record
     * - Return updated Account
     * 
     * @param request The deposit request containing accountId, amount, description
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return The updated Account with new balance
     */

    @Transactional
    public Account deposit(DepositRequest request, Long currentUserId, String currentUserRole) {
        // Validate amount
        if (request.getAmount() == null || request.getAmount() <= 0) {
            throw new BadRequestException("Amount must be greater than 0.");
        }

        // Ownership check (throws 403 for unauthorized customers)
        Account account = accountService.verifyAccountOwnershipByNumber(
                request.getAccountNumber(), currentUserId, currentUserRole);

        if ("CLOSED".equals(account.getStatus())) {
            throw new AccountAlreadyClosedException("Cannot perform deposit on a CLOSED account.");
        }

        // Update balance
        account.setBalance(account.getBalance() + request.getAmount());
        accountRepository.save(account);

        // Create transaction record
        Transaction transaction = new Transaction();
        transaction.setAccountId(account.getAccountId());
        transaction.setAmount(request.getAmount());
        transaction.setTransactionType("DEPOSIT");
        transaction.setDescription(request.getDescription());
        transaction.setBalanceAfter(account.getBalance());
        transactionRepository.save(transaction);

        return account;
    }

    /**
     * Process a withdrawal transaction.
     * Per FR5:
     * - Validate amount > 0
     * - Ensure accountId exists
     * - CUSTOMER: must own the account; SYSTEM_ADMIN: any account
     * - Validate final balance >= 500.00 (FR12)
     * - Decrease account balance
     * - Create WITHDRAWAL transaction record
     * - Return updated Account
     * 
     * @param request The withdrawal request containing accountId, amount, description
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return The updated Account with new balance
     */
    @Transactional
    public Account withdraw(WithdrawRequest request, Long currentUserId, String currentUserRole) {
        // Validate amount
        if (request.getAmount() == null || request.getAmount() <= 0) {
            throw new BadRequestException("Amount must be greater than 0.");
        }

        // Ownership check (throws 403 for unauthorized customers)
        Account account = accountService.verifyAccountOwnershipByNumber(
                request.getAccountNumber(), currentUserId, currentUserRole);

        if ("CLOSED".equals(account.getStatus())) {
            throw new AccountAlreadyClosedException("Cannot perform withdrawal on a CLOSED account.");
        }

        // Check minimum balance constraint (FR12)
        double newBalance = account.getBalance() - request.getAmount();
        if (newBalance < MINIMUM_BALANCE && newBalance != 0.0) {
            throw new BadRequestException("Insufficient funds. Minimum balance of 500.00 must be maintained.");
        }

        // Update balance
        account.setBalance(newBalance);
        accountRepository.save(account);

        // Create transaction record
        Transaction transaction = new Transaction();
        transaction.setAccountId(account.getAccountId());
        transaction.setAmount(request.getAmount());
        transaction.setTransactionType("WITHDRAWAL");
        transaction.setDescription(request.getDescription());
        transaction.setBalanceAfter(newBalance);
        transactionRepository.save(transaction);

        return account;
    }

    /**
     * Process a transfer transaction atomically.
     * Per FR6, FR11, FR12:
     * - Validate amount > 0
     * - Validate both accounts exist and are different
     * - CUSTOMER: fromAccountId must be owned by caller; toAccountId can be any existing account
     * - SYSTEM_ADMIN: no restriction on either side
     * - Validate source account has sufficient balance (min 500.00 after transfer)
     * - Perform atomic credit and debit operations
     * - Create two TRANSFER transaction records (one for each account)
     * - Return updated source Account
     * 
     * Per FR11: Uses @Transactional to ensure atomicity - all operations succeed or all fail.
     * 
     * @param request The transfer request containing fromAccountId, toAccountId, amount, description
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return The updated source Account with new balance
     */
    @Transactional
    public Account transfer(TransferRequest request, Long currentUserId, String currentUserRole) {
        // Validate amount
        if (request.getAmount() == null || request.getAmount() <= 0) {
            throw new BadRequestException("Amount must be greater than 0.");
        }

        // Resolve source (sender) account
        Account fromAccount;
        if (request.getSenderAccountNumber() != null && !request.getSenderAccountNumber().isBlank()) {
            fromAccount = accountService.verifyAccountOwnershipByNumber(
                    request.getSenderAccountNumber(), currentUserId, currentUserRole);
        } else {
            if ("SYSTEM_ADMIN".equals(currentUserRole)) {
                throw new BadRequestException("Admin must specify a sender account number.");
            }
            List<Account> callerAccounts = accountRepository.findByUserId(currentUserId);
            List<Account> activeCallerAccounts = callerAccounts.stream()
                    .filter(a -> "ACTIVE".equals(a.getStatus()))
                    .toList();
            if (activeCallerAccounts.isEmpty()) {
                throw new BadRequestException("You do not have any active accounts to transfer from.");
            } else if (activeCallerAccounts.size() == 1) {
                fromAccount = activeCallerAccounts.get(0);
            } else {
                throw new BadRequestException("You have multiple active accounts. Please specify a senderAccountNumber.");
            }
        }

        // Resolve destination (recipient) account
        Account toAccount;
        if (request.getRecipientAccountNumber() != null && !request.getRecipientAccountNumber().isBlank()) {
            toAccount = accountRepository.findByAccountNumber(request.getRecipientAccountNumber())
                    .orElseThrow(() -> new ResourceNotFoundException("Destination account not found."));
        } else if (request.getRecipientId() != null) {
            toAccount = accountRepository.findById(request.getRecipientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Destination account not found."));
        } else {
            throw new BadRequestException("Recipient account number or ID is required.");
        }

        // Validate accounts are different
        if (fromAccount.getAccountId().equals(toAccount.getAccountId())) {
            throw new BadRequestException("Source and destination accounts must be different.");
        }

        if ("CLOSED".equals(fromAccount.getStatus())) {
            throw new AccountAlreadyClosedException("Cannot transfer from a CLOSED account.");
        }

        if ("CLOSED".equals(toAccount.getStatus())) {
            throw new AccountAlreadyClosedException("Cannot transfer to a CLOSED account.");
        }

        // Check minimum balance constraint for source account (FR12)
        double newFromBalance = fromAccount.getBalance() - request.getAmount();
        if (newFromBalance < MINIMUM_BALANCE && newFromBalance != 0.0) {
            throw new BadRequestException("Insufficient funds. Minimum balance of 500.00 must be maintained.");
        }

        // Debit source account
        fromAccount.setBalance(newFromBalance);
        accountRepository.save(fromAccount);

        // Credit destination account
        toAccount.setBalance(toAccount.getBalance() + request.getAmount());
        accountRepository.save(toAccount);

        // Create transaction record for source account (debit)
        Transaction fromTransaction = new Transaction();
        fromTransaction.setAccountId(fromAccount.getAccountId());
        fromTransaction.setAmount(request.getAmount());
        fromTransaction.setTransactionType("TRANSFER_OUT");
        fromTransaction.setDescription(request.getDescription());
        fromTransaction.setRecipientAccountId(toAccount.getAccountId());
        fromTransaction.setBalanceAfter(fromAccount.getBalance());
        transactionRepository.save(fromTransaction);

        // Create transaction record for destination account (credit)
        Transaction toTransaction = new Transaction();
        toTransaction.setAccountId(toAccount.getAccountId());
        toTransaction.setAmount(request.getAmount());
        toTransaction.setTransactionType("TRANSFER_IN");
        toTransaction.setDescription(request.getDescription());
        toTransaction.setRecipientAccountId(fromAccount.getAccountId());
        toTransaction.setBalanceAfter(toAccount.getBalance());
        transactionRepository.save(toTransaction);

        return fromAccount;
    }

    /**
     * Retrieve transaction history for a specific account with ownership check.
     * Per FR7: Sorted in descending order by transactionDate (newest first).
     * CUSTOMER: only their own accounts.
     * SYSTEM_ADMIN: any account.
     * 
     * @param accountId The account ID to get transactions for
     * @param currentUserId The authenticated user's ID
     * @param currentUserRole The authenticated user's role
     * @return List of transactions sorted by date descending
     */
    public List<Transaction> getTransactionsByAccountId(Long accountId, Long currentUserId, String currentUserRole) {
        // Ownership check (throws 403 for unauthorized customers)
        accountService.verifyAccountOwnership(accountId, currentUserId, currentUserRole);

        return transactionRepository.findByAccountIdOrderByTransactionDateDesc(accountId);
    }

    /**
     * Retrieve all transactions system-wide with optional filters (admin only).
     * Supports pagination and filtering by userId, accountId, date range, and transaction type.
     * 
     * @param pageable Pagination parameters
     * @param userId Optional filter by user ID (finds accounts owned by user, then transactions)
     * @param accountId Optional filter by account ID
     * @param startDate Optional start date filter
     * @param endDate Optional end date filter
     * @param transactionType Optional transaction type filter
     * @return Paginated list of transactions
     */
    public Page<Transaction> getAllTransactions(Pageable pageable, Long userId, Long accountId,
                                                LocalDateTime startDate, LocalDateTime endDate,
                                                String transactionType) {
        Specification<Transaction> spec = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (accountId != null) {
                predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));
            }

            if (userId != null) {
                // Find all account IDs belonging to this user
                List<Account> userAccounts = accountRepository.findByUserId(userId);
                List<Long> accountIds = userAccounts.stream()
                        .map(Account::getAccountId)
                        .toList();
                if (!accountIds.isEmpty()) {
                    predicates.add(root.get("accountId").in(accountIds));
                } else {
                    // No accounts for this user — return empty result
                    predicates.add(criteriaBuilder.disjunction());
                }
            }

            if (startDate != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }

            if (endDate != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }

            if (transactionType != null && !transactionType.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("transactionType"), transactionType));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        return transactionRepository.findAll(spec, pageable);
    }

    /**
     * Retrieve a paginated list of transactions affecting a specific account.
     */
    public Page<Transaction> getAuditForAccount(Long accountId, Pageable pageable,
                                                LocalDateTime startDate, LocalDateTime endDate,
                                                String transactionType) {
        Specification<Transaction> spec = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));

            if (startDate != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }

            if (endDate != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }

            if (transactionType != null && !transactionType.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("transactionType"), transactionType));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        return transactionRepository.findAll(spec, pageable);
    }

    /**
     * Retrieve an aggregate paginated view across all of a user's accounts.
     */
    public Page<Transaction> getAuditForUser(Long userId, Pageable pageable, Long accountId,
                                             LocalDateTime startDate, LocalDateTime endDate,
                                             String transactionType) {
        List<Account> userAccounts = accountRepository.findByUserId(userId);
        List<Long> userAccountIds = userAccounts.stream()
                .map(Account::getAccountId)
                .toList();

        if (userAccountIds.isEmpty()) {
            return Page.empty();
        }

        Specification<Transaction> spec = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (accountId != null) {
                if (!userAccountIds.contains(accountId)) {
                    throw new AccessDeniedException("You do not have permission to access this account.");
                }
                predicates.add(criteriaBuilder.equal(root.get("accountId"), accountId));
            } else {
                predicates.add(root.get("accountId").in(userAccountIds));
            }

            if (startDate != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }

            if (endDate != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }

            if (transactionType != null && !transactionType.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("transactionType"), transactionType));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        return transactionRepository.findAll(spec, pageable);
    }
}
