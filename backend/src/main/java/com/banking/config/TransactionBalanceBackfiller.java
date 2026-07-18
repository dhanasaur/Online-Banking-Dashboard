package com.banking.config;

import com.banking.model.Account;
import com.banking.model.Transaction;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * One-time backfill job that replays each account's transactions chronologically
 * to populate balance_after for rows where it is NULL.
 * Runs on startup after AdminSeeder.
 */
@Component
@Order(2)
public class TransactionBalanceBackfiller implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(TransactionBalanceBackfiller.class);
    private static final double INITIAL_BALANCE = 500.00;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Override
    public void run(String... args) {
        List<Account> accounts = accountRepository.findAll();
        int backfilledCount = 0;

        for (Account account : accounts) {
            List<Transaction> transactions = transactionRepository
                    .findByAccountIdOrderByTransactionDateDesc(account.getAccountId());

            // Sort ascending (oldest first) for replay
            transactions.sort(Comparator.comparing(Transaction::getTransactionDate));

            // Check if any need backfill
            boolean needsBackfill = transactions.stream().anyMatch(t -> t.getBalanceAfter() == null);
            if (!needsBackfill) continue;

            double runningBalance = INITIAL_BALANCE;

            for (Transaction txn : transactions) {
                if (txn.getBalanceAfter() != null) {
                    // Already populated, use it as anchor
                    runningBalance = txn.getBalanceAfter();
                    continue;
                }

                switch (txn.getTransactionType()) {
                    case "DEPOSIT", "TRANSFER_IN" -> runningBalance += txn.getAmount();
                    case "WITHDRAWAL", "TRANSFER_OUT" -> runningBalance -= txn.getAmount();
                }

                txn.setBalanceAfter(runningBalance);
                transactionRepository.save(txn);
                backfilledCount++;
            }
        }

        if (backfilledCount > 0) {
            logger.info("Backfilled balance_after for {} transaction(s).", backfilledCount);
        } else {
            logger.info("No transactions need balance_after backfill.");
        }
    }
}
