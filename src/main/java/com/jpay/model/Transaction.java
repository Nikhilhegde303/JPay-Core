package com.jpay.model;

import java.math.BigDecimal;

public class Transaction {
    private String transactionId;
    private String fromAccountId;
    private String toAccountId;
    private BigDecimal amount;
    private String status;
    private long timestamp;

    public Transaction(String transactionId, String fromAccountId, String toAccountId, BigDecimal amount, String status) {
        this.transactionId = transactionId;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
        this.status = status;
        this.timestamp = System.currentTimeMillis();
    }

    public String getTransactionId() { return transactionId; }
    public String getFromAccountId() { return fromAccountId; }
    public String getToAccountId() { return toAccountId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public long getTimestamp() { return timestamp; }
    
    // We can update the status (e.g., PENDING to SUCCESS)
    public void setStatus(String status) {
        this.status = status;
    }
}