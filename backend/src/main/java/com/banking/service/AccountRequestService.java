package com.banking.service;
import com.banking.dto.CreateAccountRequest;
import com.banking.exception.*;
import com.banking.model.Account;
import com.banking.model.AccountRequest;
import com.banking.model.AccountRequestStatus;
import com.banking.repository.AccountRepository;
import com.banking.repository.AccountRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/**
 * Service layer for AccountRequest management.
 * Implements business rules for submitting and reviewing overage requests.
 */
@Service
public class AccountRequestService {

    @Value("${accounts.max-per-customer:3}")
    private int maxAccountsPerCustomer;

    @Autowired
    private AccountRequestRepository accountRequestRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AccountService accountService;

    /**
     * Submit a new account request.
     * Enforces that the user is at/over the cap and has no pending requests.
     */

    @Transactional
    public AccountRequest submitRequest(Long callerId, String reason) {
        // Must be at or over cap to submit request
        long activeAccountsCount = accountRepository.countByUserIdAndStatus(callerId, "ACTIVE");
        if (activeAccountsCount < maxAccountsPerCustomer) {
            throw new ConflictException("You are currently under the account cap of " + maxAccountsPerCustomer + 
                    " accounts. Please open an account directly using the self-service endpoint.");
        }

        // Must have at most one PENDING request
        if (accountRequestRepository.existsByUserIdAndStatus(callerId, AccountRequestStatus.PENDING)) {
            throw new AccountRequestAlreadyPendingException("You already have a pending account request.");
        }

        AccountRequest request = new AccountRequest();
        request.setUserId(callerId);
        request.setReason(reason);
        request.setStatus(AccountRequestStatus.PENDING);
        return accountRequestRepository.save(request);
    }

    /**
     * Review an existing account request (approve/deny).
     * Must be atomic: creates the account on approval, otherwise rolls back.
     */
    @Transactional
    public AccountRequest reviewRequest(Long requestId, Long adminId, AccountRequestStatus decision, String note, CreateAccountRequest accountDetails) {
        AccountRequest request = accountRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Account request not found with ID: " + requestId));

        if (request.getStatus() != AccountRequestStatus.PENDING) {
            throw new ConflictException("Request is already in " + request.getStatus() + " status.");
        }

        if (decision == AccountRequestStatus.APPROVED) {
            if (accountDetails == null) {
                throw new BadRequestException("Account details are required to approve the request.");
            }
            // Ensure target user matches request user
            accountDetails.setUserId(request.getUserId());

            // Delegate to create account
            Account resultingAccount = accountService.createAccount(accountDetails);

            request.setStatus(AccountRequestStatus.APPROVED);
            request.setResultingAccountId(resultingAccount.getAccountId());
        } else if (decision == AccountRequestStatus.DENIED) {
            request.setStatus(AccountRequestStatus.DENIED);
        } else {
            throw new BadRequestException("Invalid decision status. Must be APPROVED or DENIED.");
        }
        request.setAdminNote(note);
        request.setReviewedBy(adminId);
        request.setReviewedAt(LocalDateTime.now());
        return accountRequestRepository.save(request);
    }

    /**
     * Reusable ownership check for account requests.
     */

    public AccountRequest verifyRequestOwnership(Long requestId, Long currentUserId, String currentUserRole) {
        AccountRequest request = accountRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Account request not found with ID: " + requestId));
        if (!"SYSTEM_ADMIN".equals(currentUserRole) && !request.getUserId().equals(currentUserId)) {
            throw new AccessDeniedException("You do not have permission to access this request.");
        }
        return request;
    }
}
