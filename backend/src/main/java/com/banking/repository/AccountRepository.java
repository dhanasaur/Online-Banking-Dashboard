package com.banking.repository;

import com.banking.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Account entity.
 * Provides CRUD operations and custom query methods for account management.
 */
@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Find an account by its unique account number.
     * Used for uniqueness validation during account creation (FR1).
     */
    Optional<Account> findByAccountNumber(String accountNumber);

    /**
     * Check if an account with the given account number already exists.
     * Used for uniqueness validation during account creation (FR1).
     */
    boolean existsByAccountNumber(String accountNumber);

    /**
     * Find all accounts belonging to a specific user.
     * Used for ownership-based account listing.
     */
    List<Account> findByUserId(Long userId);

    /**
     * Count the active accounts owned by the customer.
     */
    long countByUserIdAndStatus(Long userId, String status);
}
