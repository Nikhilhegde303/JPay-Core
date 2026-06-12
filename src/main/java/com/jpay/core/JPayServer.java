package com.jpay.core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class JPayServer {

    // The port where J-Pay listens for Node.js requests
    private static final int PORT = 5050;
    
    // We instantiate our brain (the LedgerEngine)
    private static final LedgerEngine engine = new LedgerEngine();

    public static void main(String[] args) {
        
        // --- Setup Dummy Data for Testing ---
        // We will remove this later when we add the PostgreSQL database!
        engine.createAccount("PATIENT_101", new BigDecimal("1000.00"));
        engine.createAccount("DOCTOR_202", new BigDecimal("5000.00"));

        // Stage 6 Concept: ExecutorService (Thread Pool)
        // Java 21 feature: Virtual Threads are incredibly lightweight. We can spawn millions of them.
        try (ExecutorService threadPool = Executors.newVirtualThreadPerTaskExecutor();
             ServerSocket serverSocket = new ServerSocket(PORT)) {

            System.out.println("✅ J-Pay Core Ledger started. Listening on port " + PORT + "...");

            // The Infinite Loop: The server stays awake forever accepting clients
            while (true) {
                // The server PAUSES on this next line until someone connects
                Socket clientSocket = serverSocket.accept(); 
                System.out.println("🔗 New connection received!");

                // Hand the request off to a Virtual Thread so the main server can go back to listening immediately
                threadPool.submit(() -> handleClientRequest(clientSocket));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --- The Worker Method (Executed by Virtual Threads) ---
    private static void handleClientRequest(Socket clientSocket) {
        // try-with-resources: Automatically closes the network streams when done
        try (
            BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true)
        ) {
            // Read the raw string coming over the network (e.g., "TRANSFER,PATIENT_101,DOCTOR_202,500")
            String request = in.readLine();
            if (request == null) return;

            System.out.println("📥 Received Command: " + request);

            // Parse the command
            String[] parts = request.split(",");
            String command = parts[0];

            if ("TRANSFER".equals(command)) {
                String fromId = parts[1];
                String toId = parts[2];
                BigDecimal amount = new BigDecimal(parts[3]);

                // Call our locking engine!
                engine.transferFunds(fromId, toId, amount);
                
                // Send success back to Node.js
                out.println("SUCCESS: Transferred " + amount + " from " + fromId + " to " + toId);
            } else {
                out.println("ERROR: Unknown Command");
            }

        } catch (Exception e) {
            // If Insufficient Funds or anything else fails, send the error back to the client
            System.err.println("❌ Transaction Failed: " + e.getMessage());
            try {
                PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true);
                out.println("FAILED: " + e.getMessage());
            } catch (Exception ignored) {}
        } finally {
            try {
                clientSocket.close();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}