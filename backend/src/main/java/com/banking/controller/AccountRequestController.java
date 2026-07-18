package com.banking.controller;

import com.banking.dto.AccountRequestReviewDTO;
import com.banking.dto.AccountRequestSubmitDTO;
import com.banking.dto.CreateAccountRequest;
import com.banking.model.AccountRequest;
import com.banking.model.AccountRequestStatus;
import com.banking.model.User;
import com.banking.repository.AccountRequestRepository;
import com.banking.repository.UserRepository;
import com.banking.service.AccountRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * REST Controller for Account Request (overage) management.
 * - POST   /api/account-requests       → Customer submits request
 * - GET    /api/account-requests       → Customer: own requests; Admin: all requests
 * - GET    /api/account-requests/{id}  → Owner or admin only
 * - PATCH  /api/account-requests/{id}  → Admin approves/denies
 */
@RestController
@RequestMapping("/api/account-requests")
@CrossOrigin(origins = "*")
@Tag(name = "Account Requests", description = "Overage account creation requests")
public class AccountRequestController {

    @Autowired
    private AccountRequestService accountRequestService;

    @Autowired
    private AccountRequestRepository accountRequestRepository;

    @Autowired
    private UserRepository userRepository;

    /**
     * Customer submits a new account request.
     */
    @PostMapping
    @Operation(summary = "Submit an account request (Customer)",
               description = "Customer submits a request for an additional account beyond the cap.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Request submitted"),
        @ApiResponse(responseCode = "409", description = "Under cap or already has a PENDING request")
    })
    public ResponseEntity<AccountRequest> submitRequest(@RequestBody(required = false) AccountRequestSubmitDTO body,
                                                         Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        String reason = (body != null) ? body.getReason() : null;
        AccountRequest created = accountRequestService.submitRequest(ctx.userId, reason);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    /**
     * List account requests.
     * CUSTOMER: own requests only (filterable by status).
     * SYSTEM_ADMIN: all requests (filterable by status, userId, date range).
     */
    @GetMapping
    @Operation(summary = "List account requests",
               description = "CUSTOMER: own requests. SYSTEM_ADMIN: all requests with filters.")
    public ResponseEntity<Page<AccountRequest>> listRequests(
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Filter by status") @RequestParam(required = false) String status,
            @Parameter(description = "Filter by user ID (admin only)") @RequestParam(required = false) Long userId,
            @Parameter(description = "Start date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @Parameter(description = "End date filter") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication) {

        UserContext ctx = resolveUser(authentication);
        boolean isAdmin = "SYSTEM_ADMIN".equals(ctx.role);

        Specification<AccountRequest> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (!isAdmin) {
                // Customer only sees their own
                predicates.add(cb.equal(root.get("userId"), ctx.userId));
            } else if (userId != null) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }

            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), AccountRequestStatus.valueOf(status)));
            }

            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }

            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AccountRequest> results = accountRequestRepository.findAll(spec, pageable);
        return ResponseEntity.ok(results);
    }

    /**
     * Get a single request by ID.
     * Owner or admin only.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get request details", description = "Owner or admin only.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Request found"),
        @ApiResponse(responseCode = "403", description = "Not the owner"),
        @ApiResponse(responseCode = "404", description = "Request not found")
    })
    public ResponseEntity<AccountRequest> getRequestById(@PathVariable Long id,
                                                          Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        AccountRequest request = accountRequestService.verifyRequestOwnership(id, ctx.userId, ctx.role);
        return ResponseEntity.ok(request);
    }

    /**
     * Admin reviews (approve/deny) a request.
     */
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "Review a request (Admin only)",
               description = "Approve or deny a PENDING request. On approval, account details are required.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Request reviewed"),
        @ApiResponse(responseCode = "400", description = "Invalid status or missing account details"),
        @ApiResponse(responseCode = "403", description = "Not an admin"),
        @ApiResponse(responseCode = "404", description = "Request not found"),
        @ApiResponse(responseCode = "409", description = "Request is not PENDING")
    })
    public ResponseEntity<AccountRequest> reviewRequest(@PathVariable Long id,
                                                         @Valid @RequestBody AccountRequestReviewDTO body,
                                                         Authentication authentication) {
        UserContext ctx = resolveUser(authentication);
        AccountRequestStatus decision = AccountRequestStatus.valueOf(body.getStatus());

        CreateAccountRequest accountDetails = null;
        if (decision == AccountRequestStatus.APPROVED) {
            accountDetails = new CreateAccountRequest();
            accountDetails.setAccountNumber(body.getAccountNumber());
            accountDetails.setAccountHolderName(body.getAccountHolderName());
            accountDetails.setAccountType(body.getAccountType());
        }

        AccountRequest reviewed = accountRequestService.reviewRequest(
                id, ctx.userId, decision, body.getAdminNote(), accountDetails);
        return ResponseEntity.ok(reviewed);
    }

    /**
     * Helper to resolve the authenticated user's ID and role.
     */
    private UserContext resolveUser(Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return new UserContext(user.getId(), user.getRole());
    }

    private record UserContext(Long userId, String role) {}
}
