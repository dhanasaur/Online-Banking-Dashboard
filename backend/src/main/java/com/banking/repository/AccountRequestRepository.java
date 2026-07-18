package com.banking.repository;

import com.banking.model.AccountRequest;
import com.banking.model.AccountRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for AccountRequest entity.
 * Supports CRUD, specifications, and existence checks.
 */
@Repository
public interface AccountRequestRepository extends JpaRepository<AccountRequest, Long>, JpaSpecificationExecutor<AccountRequest> {

    /**
     * Check if a user has a request with a specific status (e.g., PENDING).
     */
    boolean existsByUserIdAndStatus(Long userId, AccountRequestStatus status);
}
