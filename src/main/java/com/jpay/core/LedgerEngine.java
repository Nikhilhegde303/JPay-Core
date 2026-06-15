package com.jpay.core;

import com.jpay.model.Account;
import com.jpay.model.Transaction;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LedgerEngine {
    
    private final ConcurrentHashMap<String, Account> accountVault;
    private final DatabaseConnector dbConnector;
    
    // NEW: Instantiate our File Logger
    private final WriteAheadLogger wal;

    public LedgerEngine() {
        this.accountVault = new ConcurrentHashMap<>();
        this.dbConnector = new DatabaseConnector();
        this.wal = new WriteAheadLogger(); // NEW
    }

    public void createAccount(String accountId, BigDecimal initialBalance) {
        accountVault.put(accountId, new Account(accountId, initialBalance));
        dbConnector.createAccountInDb(accountId, initialBalance);
    }

    public Account getAccount(String accountId) {
        return accountVault.get(accountId);
    }

    public Transaction transferFunds(String fromId, String toId, BigDecimal amount) {
        Account fromAccount = accountVault.get(fromId);
        Account toAccount = accountVault.get(toId);

        if (fromAccount == null || toAccount == null) {
            throw new IllegalArgumentException("One or both accounts do not exist.");
        }

        Account firstLock = fromId.compareTo(toId) < 0 ? fromAccount : toAccount;
        Account secondLock = fromId.compareTo(toId) < 0 ? toAccount : fromAccount;

        firstLock.getLock().lock();
        secondLock.getLock().lock();

        try {
            if (fromAccount.getBalance().compareTo(amount) < 0) {
                throw new IllegalStateException("Insufficient funds in account: " + fromId);
            }

            // Generate the ID early so we can log it
            String txnId = "TXN-" + UUID.randomUUID().toString().substring(0, 8);

            // NEW: 1. WRITE TO WAL (PENDING) before touching memory or the database
            wal.logTransaction(txnId, fromId, toId, amount, "PENDING");

            // 2. Perform memory transfer
            fromAccount.deductFunds(amount);
            toAccount.addFunds(amount);

            // 3. Database Persistence
            boolean dbSuccess = dbConnector.recordTransfer(fromId, toId, amount, txnId);

            if (!dbSuccess) {
                fromAccount.addFunds(amount); 
                toAccount.deductFunds(amount); 
                
                // NEW: Log the failure to the hard drive
                wal.logTransaction(txnId, fromId, toId, amount, "FAILED_DB_ROLLBACK");
                throw new RuntimeException("Database persistence failed. In-memory state rolled back.");
            }

            // NEW: 4. Log the ultimate success to the hard drive
            wal.logTransaction(txnId, fromId, toId, amount, "SUCCESS");

            return new Transaction(txnId, fromId, toId, amount, "SUCCESS");

        } finally {
            secondLock.getLock().unlock();
            firstLock.getLock().unlock();
        }
    }
}