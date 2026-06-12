package com.jpay.core;

import com.jpay.model.Account;
import com.jpay.model.Transaction;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LedgerEngine {
    
    // Stage 4 Concept: ConcurrentHashMap
    // We use this instead of HashMap because multiple threads will be reading/writing accounts simultaneously.
    private final ConcurrentHashMap<String, Account> accountVault;

    public LedgerEngine() {
        this.accountVault = new ConcurrentHashMap<>();
    }

    // Method to register a new account into the engine
    public void createAccount(String accountId, BigDecimal initialBalance) {
        accountVault.put(accountId, new Account(accountId, initialBalance));
    }

    public Account getAccount(String accountId) {
        return accountVault.get(accountId);
    }

    // --- THE CORE TRANSFER LOGIC (Stage 6: Multithreading) ---
    public Transaction transferFunds(String fromId, String toId, BigDecimal amount) {
        Account fromAccount = accountVault.get(fromId);
        Account toAccount = accountVault.get(toId);

        if (fromAccount == null || toAccount == null) {
            throw new IllegalArgumentException("One or both accounts do not exist.");
        }

        // 1. DEADLOCK PREVENTION: Determine lock order lexicographically
        Account firstLock = fromId.compareTo(toId) < 0 ? fromAccount : toAccount;
        Account secondLock = fromId.compareTo(toId) < 0 ? toAccount : fromAccount;

        // 2. Acquire Locks in order
        firstLock.getLock().lock();
        secondLock.getLock().lock();

        // Stage 5 Concept: try-finally block.
        // We MUST put the unlock code in a 'finally' block. 
        // If an error happens (like insufficient funds), the locks are still released.
        try {
            // 3. Check for sufficient balance
            if (fromAccount.getBalance().compareTo(amount) < 0) {
                throw new IllegalStateException("Insufficient funds in account: " + fromId);
            }

            // 4. Perform the transfer (Critical Section)
            fromAccount.deductFunds(amount);
            toAccount.addFunds(amount);

            // 5. Generate the Transaction Record
            String txnId = "TXN-" + UUID.randomUUID().toString().substring(0, 8);
            return new Transaction(txnId, fromId, toId, amount, "SUCCESS");

        } finally {
            // 6. Release Locks in reverse order
            secondLock.getLock().unlock();
            firstLock.getLock().unlock();
        }
    }
}