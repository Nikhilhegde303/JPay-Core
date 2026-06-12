package com.jpay.core;

import io.github.cdimascio.dotenv.Dotenv;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class DatabaseConnector {

    // Load the .env file automatically
    private static final Dotenv dotenv = Dotenv.load();

    // Fetch the secrets safely
    private static final String DB_URL = dotenv.get("DB_URL");
    private static final String DB_USER = dotenv.get("DB_USER");
    private static final String DB_PASSWORD = dotenv.get("DB_PASSWORD");

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    public void createAccountInDb(String accountId, BigDecimal initialBalance) {
        String sql = "INSERT INTO accounts (id, balance) VALUES (?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, accountId);
            pstmt.setBigDecimal(2, initialBalance);
            pstmt.executeUpdate();
            System.out.println("🗄️ DB: Account created for " + accountId);

        } catch (SQLException e) {
            System.err.println("🗄️ DB Error: Could not create account. " + e.getMessage());
        }
    }

    public boolean recordTransfer(String fromId, String toId, BigDecimal amount, String txnId) {
        String deductSql = "UPDATE accounts SET balance = balance - ? WHERE id = ?";
        String addSql = "UPDATE accounts SET balance = balance + ? WHERE id = ?";
        String logSql = "INSERT INTO transactions (transaction_id, from_account_id, to_account_id, amount, status) VALUES (?, ?, ?, ?, ?)";

        Connection conn = null;

        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {
                deductStmt.setBigDecimal(1, amount);
                deductStmt.setString(2, fromId);
                deductStmt.executeUpdate();
            }

            try (PreparedStatement addStmt = conn.prepareStatement(addSql)) {
                addStmt.setBigDecimal(1, amount);
                addStmt.setString(2, toId);
                addStmt.executeUpdate();
            }

            try (PreparedStatement logStmt = conn.prepareStatement(logSql)) {
                logStmt.setString(1, txnId);
                logStmt.setString(2, fromId);
                logStmt.setString(3, toId);
                logStmt.setBigDecimal(4, amount);
                logStmt.setString(5, "SUCCESS");
                logStmt.executeUpdate();
            }

            conn.commit();
            return true;

        } catch (SQLException e) {
            System.err.println("🚨 Transaction Failed! Rolling back database. Error: " + e.getMessage());
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            return false;
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
            }
        }
    }
}