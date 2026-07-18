package com.banking.repository;

import com.banking.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository interface for Transaction entity.
 * Provides CRUD operations and custom query methods for transaction management.
 * Extends JpaSpecificationExecutor for dynamic admin-level filtered queries.
 */

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    /**
     * Find all transactions for a specific account, sorted by transactionDate descending.
     * Per FR7: The list of transactions must be sorted in descending order by transactionDate (newest first).
     */
    List<Transaction> findByAccountIdOrderByTransactionDateDesc(Long accountId);
}
