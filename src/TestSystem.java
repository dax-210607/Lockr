import EXCEPTIONS.InsufficientFundsException;
import MODEL.ContractStatus;
import MODEL.EscrowContract;
import MODEL.LedgerEntry;
import MODEL.Milestone;
import MODEL.user;
import db.ContractDAO;
import db.DBconnection;
import db.LedgerDAO;
import db.userDAO;
import service.EscrowEngine;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class TestSystem {

    public static void main(String[] args) {
        System.out.println("==================================================");
        System.out.println("      LOCKR FULL SYSTEM & DATABASE TEST RUNNER    ");
        System.out.println("==================================================");

        // 1. Check MySQL Connection
        System.out.print("[1/6] Testing MySQL Connection... ");
        Connection con = null;
        try {
            con = DBconnection.getConnection();
            System.out.println("SUCCESS! Connected to MySQL.");
            DatabaseMetaData meta = con.getMetaData();
            System.out.println("      Database Product: " + meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion());
        } catch (SQLException e) {
            System.out.println("FAILED!");
            System.out.println("      Error message: " + e.getMessage());
            System.out.println("\nPossible causes:");
            System.out.println("  1. MySQL Server is not running on localhost:3306.");
            System.out.println("  2. Incorrect password in DBconnection.java (current: 'd210607@M').");
            System.out.println("  3. Database 'LOCKR' does not exist yet.");
            return;
        }

        // 2. Check and Ensure Tables Exist
        System.out.print("[2/6] Verifying Database Schema & Tables... ");
        try (Statement stmt = con.createStatement()) {
            // Create database & tables if not present
            stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS LOCKR;");
            stmt.executeUpdate("USE LOCKR;");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS users (" +
                    "user_id INT PRIMARY KEY, " +
                    "name VARCHAR(100) NOT NULL, " +
                    "balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00);");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS contracts (" +
                    "contract_id INT PRIMARY KEY, " +
                    "buyer_id INT NOT NULL, " +
                    "seller_id INT NOT NULL, " +
                    "status VARCHAR(20) NOT NULL, " +
                    "locked_funds DECIMAL(15, 2) NOT NULL DEFAULT 0.00, " +
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                    "FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE RESTRICT, " +
                    "FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT);");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS milestones (" +
                    "milestone_id INT NOT NULL, " +
                    "contract_id INT NOT NULL, " +
                    "title VARCHAR(255) NOT NULL, " +
                    "amount DECIMAL(15, 2) NOT NULL, " +
                    "released BOOLEAN NOT NULL DEFAULT FALSE, " +
                    "PRIMARY KEY (contract_id, milestone_id), " +
                    "FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE CASCADE);");

            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS ledger (" +
                    "entry_id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "contract_id INT NULL, " +
                    "user_id INT NULL, " +
                    "action VARCHAR(50) NOT NULL, " +
                    "amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00, " +
                    "fee DECIMAL(15, 2) NOT NULL DEFAULT 0.00, " +
                    "description TEXT, " +
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                    "FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE SET NULL, " +
                    "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL);");

            System.out.println("SUCCESS! Tables `users`, `contracts`, `milestones`, `ledger` verified.");
        } catch (SQLException e) {
            System.out.println("FAILED to verify/create tables: " + e.getMessage());
            return;
        } finally {
            try { con.close(); } catch (Exception ignored) {}
        }

        // Test DAOs and Services
        userDAO userDAO = new userDAO();
        ContractDAO contractDAO = new ContractDAO();
        LedgerDAO ledgerDAO = new LedgerDAO();
        EscrowEngine engine = new EscrowEngine(userDAO, contractDAO, ledgerDAO);

        int testBuyerId = 9001;
        int testSellerId = 9002;
        int testContractId = 8801;

        try {
            // Clean up any old test records
            cleanupTest(testContractId, testBuyerId, testSellerId);

            // 3. Test Module 1: User Operations
            System.out.print("[3/6] Testing Module 1 (User Creation, Balances & Exceptions)... ");
            user buyer = new user(testBuyerId, "TestBuyer", new BigDecimal("10000.00"));
            user seller = new user(testSellerId, "TestSeller", new BigDecimal("500.00"));
            userDAO.createUser(buyer);
            userDAO.createUser(seller);

            user fetchedBuyer = userDAO.findById(testBuyerId);
            if (fetchedBuyer == null || fetchedBuyer.getBalance().compareTo(new BigDecimal("10000.00")) != 0) {
                throw new RuntimeException("UserDAO findById failed for Buyer.");
            }

            // Test InsufficientFundsException
            boolean exceptionCaught = false;
            try {
                fetchedBuyer.withdraw(new BigDecimal("20000.00"));
            } catch (InsufficientFundsException e) {
                exceptionCaught = true;
            }
            if (!exceptionCaught) {
                throw new RuntimeException("Expected InsufficientFundsException when overdrawing, but none was thrown.");
            }
            System.out.println("PASSED! Users persisted, fetched, and exception handled.");

            // 4. Test Module 2: Contract & Milestone Persistence
            System.out.print("[4/6] Testing Module 2 (Contracts & Milestones DAO)... ");
            EscrowContract contract = new EscrowContract(testContractId, buyer, seller);
            contract.addMilestone(new Milestone(1, "Phase 1 - Wireframes", new BigDecimal("3000.00")));
            contract.addMilestone(new Milestone(2, "Phase 2 - Development", new BigDecimal("4000.00")));
            contractDAO.createContract(contract);

            EscrowContract fetchedContract = contractDAO.findById(testContractId);
            if (fetchedContract == null || fetchedContract.getMilestones().size() != 2) {
                throw new RuntimeException("ContractDAO findById failed to reconstruct contract and milestones.");
            }
            if (fetchedContract.getTotalContractValue().compareTo(new BigDecimal("7000.00")) != 0) {
                throw new RuntimeException("Total contract value mismatch.");
            }
            System.out.println("PASSED! EscrowContract and 2 Milestones saved and hydrated.");

            // 5. Test Module 3: EscrowEngine (Funding, Milestone Release, Fee Math)
            System.out.print("[5/6] Testing Module 3 (EscrowEngine Funding, Fee Math & Rollback)... ");

            // 5a. Fund Contract
            engine.fundContract(testContractId);
            user postFundBuyer = userDAO.findById(testBuyerId);
            EscrowContract postFundContract = contractDAO.findById(testContractId);

            if (postFundBuyer.getBalance().compareTo(new BigDecimal("3000.00")) != 0) {
                throw new RuntimeException("Buyer balance after funding expected $3000.00 but got " + postFundBuyer.getBalance());
            }
            if (postFundContract.getStatus() != ContractStatus.FUNDED || postFundContract.getLockedFunds().compareTo(new BigDecimal("7000.00")) != 0) {
                throw new RuntimeException("Contract status or locked funds incorrect after funding.");
            }

            // 5b. Milestone Payout (Phase 1: $3000 -> 2% fee = $60, Net Seller Payout = $2940)
            engine.releaseMilestone(testContractId, 1);
            user postMilestoneSeller = userDAO.findById(testSellerId);
            EscrowContract postMilestoneContract = contractDAO.findById(testContractId);

            BigDecimal expectedSellerBalance = new BigDecimal("500.00").add(new BigDecimal("2940.00")); // $3440.00
            if (postMilestoneSeller.getBalance().compareTo(expectedSellerBalance) != 0) {
                throw new RuntimeException("Seller balance expected " + expectedSellerBalance + " but got " + postMilestoneSeller.getBalance());
            }
            if (postMilestoneContract.getLockedFunds().compareTo(new BigDecimal("4000.00")) != 0) {
                throw new RuntimeException("Remaining locked funds expected $4000.00 but got " + postMilestoneContract.getLockedFunds());
            }

            // 5c. Dispute & Resolution Test
            engine.raiseDispute(testContractId, "Quality concerns for Phase 2");
            EscrowContract disputedContract = contractDAO.findById(testContractId);
            if (disputedContract.getStatus() != ContractStatus.DISPUTED) {
                throw new RuntimeException("Contract status expected DISPUTED.");
            }

            // Resolve dispute by refunding buyer
            engine.resolveDispute(testContractId, true);
            user postDisputeBuyer = userDAO.findById(testBuyerId);
            EscrowContract resolvedContract = contractDAO.findById(testContractId);

            BigDecimal expectedFinalBuyerBalance = new BigDecimal("3000.00").add(new BigDecimal("4000.00")); // $7000.00
            if (postDisputeBuyer.getBalance().compareTo(expectedFinalBuyerBalance) != 0) {
                throw new RuntimeException("Buyer balance after refund expected " + expectedFinalBuyerBalance + " but got " + postDisputeBuyer.getBalance());
            }
            if (resolvedContract.getStatus() != ContractStatus.COMPLETED || resolvedContract.getLockedFunds().compareTo(BigDecimal.ZERO) != 0) {
                throw new RuntimeException("Resolved contract should be COMPLETED with 0.00 locked funds.");
            }
            System.out.println("PASSED! Funding, 2% Fee Math ($60.00), Seller payout ($2940.00), Dispute & Refund ($4000.00) verified.");

            // 6. Test Module 4: Audit Ledger Verification
            System.out.print("[6/6] Testing Module 4 (Audit Ledger Logs)... ");
            List<LedgerEntry> entries = ledgerDAO.getEntriesByContractId(testContractId);
            if (entries.isEmpty()) {
                throw new RuntimeException("No audit ledger entries found for test contract.");
            }
            System.out.println("PASSED! Recorded " + entries.size() + " audit events for Contract #" + testContractId + ".");

            System.out.println("\n--------------------------------------------------");
            System.out.println("SAMPLE AUDIT TRAIL LOG:");
            for (LedgerEntry e : entries) {
                System.out.println("  " + e);
            }
            System.out.println("--------------------------------------------------");

            System.out.println("\n>>> ALL TESTS PASSED! ALL 4 MODULES ARE 100% OPERATIONAL. <<<");

        } catch (Exception e) {
            System.out.println("\nTEST FAILED WITH EXCEPTION:");
            e.printStackTrace();
        } finally {
            // Cleanup test data
            cleanupTest(testContractId, testBuyerId, testSellerId);
        }
    }

    private static void cleanupTest(int contractId, int buyerId, int sellerId) {
        try (Connection con = DBconnection.getConnection();
             Statement stmt = con.createStatement()) {
            stmt.executeUpdate("DELETE FROM ledger WHERE contract_id = " + contractId + " OR user_id IN (" + buyerId + ", " + sellerId + ");");
            stmt.executeUpdate("DELETE FROM milestones WHERE contract_id = " + contractId + ";");
            stmt.executeUpdate("DELETE FROM contracts WHERE contract_id = " + contractId + ";");
            stmt.executeUpdate("DELETE FROM users WHERE user_id IN (" + buyerId + ", " + sellerId + ");");
        } catch (Exception ignored) {
        }
    }
}

