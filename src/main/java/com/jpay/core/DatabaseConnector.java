// package com.jpay.core;

// import io.github.cdimascio.dotenv.Dotenv;

// import java.math.BigDecimal;
// import java.sql.Connection;
// import java.sql.DriverManager;
// import java.sql.PreparedStatement;
// import java.sql.SQLException;

// public class DatabaseConnector {

//     // Load the .env file automatically
//     private static final Dotenv dotenv = Dotenv.load();

//     // Fetch the secrets safely
//     private static final String DB_URL = dotenv.get("DB_URL");
//     private static final String DB_USER = dotenv.get("DB_USER");
//     private static final String DB_PASSWORD = dotenv.get("DB_PASSWORD");

//     private Connection getConnection() throws SQLException {
//         return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
//     }

//     public void createAccountInDb(String accountId, BigDecimal initialBalance) {
//         String sql = "INSERT INTO accounts (id, balance) VALUES (?, ?)";
//         try (Connection conn = getConnection();
//              PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
//             pstmt.setString(1, accountId);
//             pstmt.setBigDecimal(2, initialBalance);
//             pstmt.executeUpdate();
//             System.out.println("🗄️ DB: Account created for " + accountId);

//         } catch (SQLException e) {
//             System.err.println("🗄️ DB Error: Could not create account. " + e.getMessage());
//         }
//     }

//     public boolean recordTransfer(String fromId, String toId, BigDecimal amount, String txnId) {
//         String deductSql = "UPDATE accounts SET balance = balance - ? WHERE id = ?";
//         String addSql = "UPDATE accounts SET balance = balance + ? WHERE id = ?";
//         String logSql = "INSERT INTO transactions (transaction_id, from_account_id, to_account_id, amount, status) VALUES (?, ?, ?, ?, ?)";

//         Connection conn = null;

//         try {
//             conn = getConnection();
//             conn.setAutoCommit(false);

//             try (PreparedStatement deductStmt = conn.prepareStatement(deductSql)) {
//                 deductStmt.setBigDecimal(1, amount);
//                 deductStmt.setString(2, fromId);
//                 deductStmt.executeUpdate();
//             }

//             try (PreparedStatement addStmt = conn.prepareStatement(addSql)) {
//                 addStmt.setBigDecimal(1, amount);
//                 addStmt.setString(2, toId);
//                 addStmt.executeUpdate();
//             }

//             try (PreparedStatement logStmt = conn.prepareStatement(logSql)) {
//                 logStmt.setString(1, txnId);
//                 logStmt.setString(2, fromId);
//                 logStmt.setString(3, toId);
//                 logStmt.setBigDecimal(4, amount);
//                 logStmt.setString(5, "SUCCESS");
//                 logStmt.executeUpdate();
//             }

//             conn.commit();
//             return true;

//         } catch (SQLException e) {
//             System.err.println("🚨 Transaction Failed! Rolling back database. Error: " + e.getMessage());
//             if (conn != null) {
//                 try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
//             }
//             return false;
//         } finally {
//             if (conn != null) {
//                 try { conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
//             }
//         }
//     }
// }


// the above code wasn't handling multiple concurrent request. because it used raw JDBC connection for each new request which includes TCP connection with SSL handshake etc. So lots of request in a short span of time will activate the firewalls and does rate limiting of the cloud database services like supabase , AWS etc.
// So now in the below new code i am using HikariCP, which opens 10 connections as soon as the server loads and keeps thos in connection pool. When a Virtual Thread needs to talk to the database, it doesn't do a TCP handshake; it simply "borrows" one of the 10 open connections, runs the SQL, and puts it back in the pool for the next thread. It is infinitely faster and never triggers the firewall.


package com.jpay.core;

import io.github.cdimascio.dotenv.Dotenv;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class DatabaseConnector {

    private static final Dotenv dotenv = Dotenv.load();
    private static final String DB_URL = dotenv.get("DB_URL");
    private static final String DB_USER = dotenv.get("DB_USER");
    private static final String DB_PASSWORD = dotenv.get("DB_PASSWORD");

    // The Connection Pool
    private static HikariDataSource dataSource;

    // This static block initializes the pool exactly ONCE when the server boots
    static {
        try {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(DB_URL);
            config.setUsername(DB_USER);
            config.setPassword(DB_PASSWORD);
            
            // Optimize the pool size for our Virtual Threads
            config.setMaximumPoolSize(10); 
            config.setMinimumIdle(5);
            config.setConnectionTimeout(30000); 

            dataSource = new HikariDataSource(config);
            System.out.println("🚰 HikariCP Connection Pool initialized with 10 connections.");
        } catch (Exception e) {
            System.err.println("🚨 Failed to initialize HikariCP Database Pool: " + e.getMessage());
        }
    }

    // Threads borrow from the pool instead of making a new internet handshake!
    private Connection getConnection() throws SQLException {
        return dataSource.getConnection();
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