package com.jpay.model;

import java.math.BigDecimal;
import java.util.concurrent.locks.ReentrantLock;

public class Account {
    private String accountId;
    private BigDecimal balance;
    
    // The critical OS/Concurrency concept: A dedicated lock for this specific account
    private final ReentrantLock lock;

    // Constructor
    public Account(String accountId, BigDecimal initialBalance) {
        this.accountId = accountId;
        this.balance = initialBalance;
        this.lock = new ReentrantLock();
    }

    // --- Getters ---
    public String getAccountId() {
        return accountId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public ReentrantLock getLock() {
        return lock;
    }

    // --- Core Operations ---
    public void addFunds(BigDecimal amount) {
        this.balance = this.balance.add(amount);
    }

    public void deductFunds(BigDecimal amount) {
        this.balance = this.balance.subtract(amount);
    }
}