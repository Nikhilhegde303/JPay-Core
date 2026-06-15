package com.jpay.core;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class WriteAheadLogger {

    // The name of our local persistent file
    private static final String LOG_FILE = "ledger.log";

    // Stage 6 Concept: 'synchronized' method
    // Only one thread can physically write to the file at a time.
    public synchronized void logTransaction(String txnId, String fromId, String toId, BigDecimal amount, String status) {
        
        // Formulate the exact string we want to save
        String timestamp = LocalDateTime.now().toString();
        String logEntry = String.format("[%s] | %s | %s -> %s | AMOUNT: %s | STATUS: %s", 
                                        timestamp, txnId, fromId, toId, amount.toString(), status);

        // FileWriter(..., true) means "Append mode". We add to the bottom of the file, we don't overwrite it.
        try (FileWriter fw = new FileWriter(LOG_FILE, true);
             BufferedWriter bw = new BufferedWriter(fw);
             PrintWriter out = new PrintWriter(bw)) {
             
            out.println(logEntry);
            
            // Force the OS to write it to the physical disk immediately
            out.flush(); 

        } catch (IOException e) {
            System.err.println("🚨 CRITICAL OS ERROR: Could not write to WAL. " + e.getMessage());
            // If we can't write to the log, we must crash the transaction!
            throw new RuntimeException("WAL Failure. Aborting transaction to prevent data loss.");
        }
    }
}