import EXCEPTIONS.InsufficientFundsException;
import MODEL.ContractStatus;
import MODEL.EscrowContract;
import MODEL.LedgerEntry;
import MODEL.Milestone;
import MODEL.user;
import db.ContractDAO;
import db.LedgerDAO;
import db.TreasuryDAO;
import db.userDAO;
import service.CsvExporter;
import service.EscrowEngine;
import service.ReportExporter;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

public class main {

    private static final Scanner scanner = new Scanner(System.in);
    private static final userDAO userDAO = new userDAO();
    private static final ContractDAO contractDAO = new ContractDAO();
    private static final LedgerDAO ledgerDAO = new LedgerDAO();
    private static final TreasuryDAO treasuryDAO = new TreasuryDAO();
    private static final EscrowEngine escrowEngine = new EscrowEngine(userDAO, contractDAO, ledgerDAO);

    public static void main(String[] args) {
        System.out.println("==================================================");
        System.out.println("             WELCOME TO LOCKR ESCROW              ");
        System.out.println("  Decentralized-style Milestone Escrow System     ");
        System.out.println("==================================================");

        // Auto-initialize database and tables if not already present
        db.DatabaseInitializer.initializeDatabase();

        boolean running = true;
        while (running) {
            printMenu();
            int choice = readIntInput("Select an option (0-14): ");
            System.out.println();

            try {
                switch (choice) {
                    case 1:
                        handleCreateUser();
                        break;
                    case 2:
                        handleViewUsers();
                        break;
                    case 3:
                        handleDepositFunds();
                        break;
                    case 4:
                        handleCreateContract();
                        break;
                    case 5:
                        handleViewContracts();
                        break;
                    case 6:
                        handleFundContract();
                        break;
                    case 7:
                        handleReleaseMilestone();
                        break;
                    case 8:
                        handleRaiseDispute();
                        break;
                    case 9:
                        handleResolveDispute();
                        break;
                    case 10:
                        handleViewLedger();
                        break;
                    case 11:
                        handleViewPlatformRevenue();
                        break;
                    case 12:
                        handleExportLedgerCsv();
                        break;
                    case 13:
                        handleExportReport();
                        break;
                    case 14:
                        handleReclaimExpiredContract();
                        break;
                    case 0:
                        System.out.println("Thank you for using LOCKR. Goodbye!");
                        running = false;
                        break;
                    default:
                        System.out.println("Invalid selection. Please choose an option between 0 and 14.");
                }
            } catch (InsufficientFundsException ife) {
                System.out.println("[TRANSACTION REJECTED] Insufficient Funds: " + ife.getMessage());
            } catch (IllegalStateException | IllegalArgumentException ex) {
                System.out.println("[OPERATION ERROR] " + ex.getMessage());
            } catch (SQLException sqle) {
                System.out.println("[DATABASE ERROR] SQL Error: " + sqle.getMessage());
            } catch (Exception e) {
                System.out.println("[SYSTEM ERROR] " + e.getMessage());
            }

            if (running) {
                System.out.print("\nPress Enter to return to Main Menu...");
                scanner.nextLine();
            }
            System.out.println();
        }
    }

    private static void printMenu() {
        System.out.println("--------------------------------------------------");
        System.out.println("                   MAIN MENU                      ");
        System.out.println("--------------------------------------------------");
        System.out.println(" 1. Create New User");
        System.out.println(" 2. View All Users & Balances");
        System.out.println(" 3. Deposit Funds to User");
        System.out.println(" 4. Create Escrow Contract & Add Milestones");
        System.out.println(" 5. View Contract Details & Milestones");
        System.out.println(" 6. Fund Escrow Contract (Lock Funds)");
        System.out.println(" 7. Release Milestone Payout (with 2% Fee Math)");
        System.out.println(" 8. Raise Dispute on Contract");
        System.out.println(" 9. Resolve Dispute (Refund Buyer or Release Seller)");
        System.out.println("10. View Audit Ledger Log");
        System.out.println("11. View Platform Revenue");
        System.out.println("12. Export Audit Ledger to CSV");
        System.out.println("13. Export Contract Report (.txt)");
        System.out.println("14. Reclaim Expired/Overdue Contract");
        System.out.println(" 0. Exit");
        System.out.println("--------------------------------------------------");
    }

    private static void handleCreateUser() throws SQLException {
        System.out.println("=== CREATE NEW USER ===");
        int userId = readIntInput("Enter User ID: ");
        user existing = userDAO.findById(userId);
        if (existing != null) {
            System.out.println("Error: User with ID " + userId + " already exists (" + existing.getName() + ").");
            return;
        }

        System.out.print("Enter User Name: ");
        String name = scanner.nextLine().trim();
        BigDecimal balance = readBigDecimalInput("Enter Initial Balance: ");

        user newUser = new user(userId, name, balance);
        userDAO.createUser(newUser);
        ledgerDAO.recordEntry(0, userId, "CREATE_USER", balance, BigDecimal.ZERO,
                "Created user " + name + " with initial balance " + balance);
        System.out.println("Success! User created: " + newUser);
    }

    private static void handleViewUsers() throws SQLException {
        System.out.println("=== REGISTERED USERS ===");
        List<user> users = userDAO.getAllUsers();
        if (users.isEmpty()) {
            System.out.println("No users found in database.");
            return;
        }

        System.out.printf("%-10s | %-20s | %-15s%n", "User ID", "Name", "Balance");
        System.out.println("--------------------------------------------------");
        for (user u : users) {
            System.out.printf("%-10d | %-20s | $%-14.2f%n", u.getUserId(), u.getName(), u.getBalance());
        }
    }

    private static void handleDepositFunds() throws SQLException {
        System.out.println("=== DEPOSIT FUNDS ===");
        int userId = readIntInput("Enter User ID: ");
        user u = userDAO.findById(userId);
        if (u == null) {
            System.out.println("Error: User #" + userId + " not found.");
            return;
        }

        BigDecimal amt = readBigDecimalInput("Enter Deposit Amount: ");
        u.deposit(amt);
        userDAO.updateBalance(userId, u.getBalance());
        ledgerDAO.recordEntry(0, userId, "DEPOSIT", amt, BigDecimal.ZERO,
                "User deposited " + amt + ". New balance: " + u.getBalance());
        System.out
                .println("Success! Deposited $" + amt + " to " + u.getName() + ". Updated Balance: $" + u.getBalance());
    }

    private static void handleCreateContract() throws SQLException {
        System.out.println("=== CREATE ESCROW CONTRACT ===");
        int contractId = readIntInput("Enter Contract ID: ");
        EscrowContract existing = contractDAO.findById(contractId);
        if (existing != null) {
            System.out.println("Error: Contract #" + contractId + " already exists.");
            return;
        }

        int buyerId = readIntInput("Enter Buyer User ID: ");
        user buyer = userDAO.findById(buyerId);
        if (buyer == null) {
            System.out.println("Error: Buyer #" + buyerId + " does not exist.");
            return;
        }

        int sellerId = readIntInput("Enter Seller User ID: ");
        user seller = userDAO.findById(sellerId);
        if (seller == null) {
            System.out.println("Error: Seller #" + sellerId + " does not exist.");
            return;
        }

        if (buyerId == sellerId) {
            System.out.println("Error: Buyer and Seller cannot be the same user.");
            return;
        }

        EscrowContract contract = new EscrowContract(contractId, buyer, seller);

        int milestoneCount = readIntInput("How many milestones would you like to define? ");
        for (int i = 1; i <= milestoneCount; i++) {
            System.out.println("-- Milestone " + i + " --");
            int milestoneId = readIntInput("  Milestone ID (e.g. " + i + "): ");
            System.out.print("  Milestone Title: ");
            String title = scanner.nextLine().trim();
            BigDecimal amount = readBigDecimalInput("  Milestone Amount: ");
            LocalDate dueDate = readOptionalDateInput("  Due Date (YYYY-MM-DD, or press Enter to skip): ");

            contract.addMilestone(new Milestone(milestoneId, title, amount, dueDate));
        }

        contractDAO.createContract(contract);
        ledgerDAO.recordEntry(contractId, buyerId, "CREATE_CONTRACT", contract.getTotalContractValue(), BigDecimal.ZERO,
                "Contract #" + contractId + " created between Buyer #" + buyerId + " and Seller #" + sellerId + " with "
                        + milestoneCount + " milestones.");

        System.out.println("Success! Contract #" + contractId + " created successfully.");
        System.out.println("Total Contract Value: $" + contract.getTotalContractValue());
    }

    private static void handleViewContracts() throws SQLException {
        System.out.println("=== VIEW ESCROW CONTRACTS ===");
        List<EscrowContract> contracts = contractDAO.getAllContracts();
        if (contracts.isEmpty()) {
            System.out.println("No escrow contracts found in database.");
            return;
        }

        System.out.println("Available Contracts:");
        for (EscrowContract c : contracts) {
            System.out.printf(
                    "Contract #%d | Buyer: %s (ID: %d) | Seller: %s (ID: %d) | Status: %s | Locked Funds: $%.2f | Total Value: $%.2f%n",
                    c.getContractId(),
                    c.getBuyer().getName(), c.getBuyer().getUserId(),
                    c.getSeller().getName(), c.getSeller().getUserId(),
                    c.getStatus(),
                    c.getLockedFunds(),
                    c.getTotalContractValue());
        }

        System.out.print("\nEnter Contract ID to inspect details (or 0 to skip): ");
        int cid = readIntInput("");
        if (cid == 0)
            return;

        EscrowContract target = contractDAO.findById(cid);
        if (target == null) {
            System.out.println("Contract #" + cid + " not found.");
            return;
        }

        System.out.println("\n--------------------------------------------------");
        System.out.println("CONTRACT #" + target.getContractId() + " DETAILS");
        System.out.println("Status:       " + target.getStatus());
        System.out.println(
                "Buyer:        " + target.getBuyer().getName() + " (ID: " + target.getBuyer().getUserId() + ")");
        System.out.println(
                "Seller:       " + target.getSeller().getName() + " (ID: " + target.getSeller().getUserId() + ")");
        System.out.println("Locked Funds: $" + target.getLockedFunds());
        System.out.println("Total Value:  $" + target.getTotalContractValue());
        System.out.println("Milestones:");
        if (target.getMilestones().isEmpty()) {
            System.out.println("  (No milestones defined)");
        } else {
            for (Milestone m : target.getMilestones()) {
                String statusTag = m.isReleased() ? "RELEASED" : (m.isOverdue() ? "OVERDUE " : "PENDING ");
                String dueSuffix = m.getDueDate() != null ? " | Due: " + m.getDueDate() : "";
                System.out.printf("  [%s] #%d - %-25s : $%-10.2f%s%n",
                        statusTag,
                        m.getMilestoneId(),
                        m.getTitle(),
                        m.getAmount(),
                        dueSuffix);
            }
        }
        System.out.println("--------------------------------------------------");
    }

    private static void handleFundContract() throws SQLException {
        System.out.println("=== FUND ESCROW CONTRACT ===");
        int contractId = readIntInput("Enter Contract ID to fund: ");
        EscrowContract contract = contractDAO.findById(contractId);
        if (contract == null) {
            System.out.println("Error: Contract #" + contractId + " not found.");
            return;
        }

        System.out.println("Contract Found: Total Required = $" + contract.getTotalContractValue() + " | Buyer: "
                + contract.getBuyer().getName() + " (Balance: $" + contract.getBuyer().getBalance() + ")");
        System.out.print("Proceed to fund this contract? (y/n): ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Funding canceled.");
            return;
        }

        escrowEngine.fundContract(contractId);
        System.out.println("SUCCESS! Contract #" + contractId + " is now FUNDED.");
        System.out.println("Funds of $" + contract.getTotalContractValue() + " have been locked in escrow.");
    }

    private static void handleReleaseMilestone() throws SQLException {
        System.out.println("=== RELEASE MILESTONE PAYOUT ===");
        int contractId = readIntInput("Enter Contract ID: ");
        EscrowContract contract = contractDAO.findById(contractId);
        if (contract == null) {
            System.out.println("Error: Contract #" + contractId + " not found.");
            return;
        }

        if (contract.getStatus() != ContractStatus.FUNDED) {
            System.out.println("Error: Contract is not in FUNDED status. Current status: " + contract.getStatus());
            return;
        }

        System.out.println("Milestones for Contract #" + contractId + ":");
        for (Milestone m : contract.getMilestones()) {
            System.out.printf("  Milestone #%d: %s | Amount: $%.2f | Status: %s%n",
                    m.getMilestoneId(), m.getTitle(), m.getAmount(), m.isReleased() ? "RELEASED" : "READY TO RELEASE");
        }

        int milestoneId = readIntInput("Enter Milestone ID to release: ");
        Milestone targetMilestone = contract.getMilestoneById(milestoneId);
        if (targetMilestone == null) {
            System.out.println("Error: Milestone #" + milestoneId + " not found.");
            return;
        }

        if (targetMilestone.isReleased()) {
            System.out.println("Error: Milestone #" + milestoneId + " is already released.");
            return;
        }

        BigDecimal fee = escrowEngine.calculateFee(targetMilestone.getAmount());
        BigDecimal sellerNet = targetMilestone.getAmount().subtract(fee);

        System.out.printf("Milestone Amount: $%.2f%n", targetMilestone.getAmount());
        System.out.printf("Platform Fee (2%%): $%.2f%n", fee);
        System.out.printf("Net to Seller:    $%.2f%n", sellerNet);
        System.out.print("Confirm payout release? (y/n): ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Release canceled.");
            return;
        }

        escrowEngine.releaseMilestone(contractId, milestoneId);
        System.out.println("SUCCESS! Milestone #" + milestoneId + " has been released.");
        System.out.println("Seller received: $" + sellerNet + " (after platform fee of $" + fee + ").");

        EscrowContract updated = contractDAO.findById(contractId);
        if (updated.getStatus() == ContractStatus.COMPLETED) {
            System.out.println("*** All milestones completed! Contract #" + contractId + " marked as COMPLETED. ***");
        }
    }

    private static void handleRaiseDispute() throws SQLException {
        System.out.println("=== RAISE CONTRACT DISPUTE ===");
        int contractId = readIntInput("Enter Contract ID: ");
        System.out.print("Enter reason for dispute: ");
        String reason = scanner.nextLine().trim();

        escrowEngine.raiseDispute(contractId, reason);
        System.out.println("SUCCESS! Dispute has been logged. Contract #" + contractId + " status is now DISPUTED.");
        System.out.println("All milestone payouts are paused until the dispute is resolved.");
    }

    private static void handleResolveDispute() throws SQLException {
        System.out.println("=== RESOLVE CONTRACT DISPUTE ===");
        int contractId = readIntInput("Enter Contract ID: ");
        EscrowContract contract = contractDAO.findById(contractId);
        if (contract == null) {
            System.out.println("Error: Contract #" + contractId + " not found.");
            return;
        }

        System.out.println("Contract #" + contractId + " has $" + contract.getLockedFunds() + " locked funds.");
        System.out.println("Select resolution:");
        System.out.println("  1. Refund 100% remaining funds to Buyer (" + contract.getBuyer().getName() + ")");
        System.out.println(
                "  2. Release remaining funds to Seller (" + contract.getSeller().getName() + ") minus 2% fee");
        System.out.println("  3. Custom Percentage Split (e.g., 60% Seller / 40% Buyer)");
        int resChoice = readIntInput("Enter choice (1, 2, or 3): ");

        if (resChoice == 1) {
            escrowEngine.resolveDispute(contractId, true);
            System.out.println(
                    "SUCCESS! Dispute resolved in favor of Buyer. $" + contract.getLockedFunds() + " refunded.");
        } else if (resChoice == 2) {
            escrowEngine.resolveDispute(contractId, false);
            System.out.println("SUCCESS! Dispute resolved in favor of Seller.");
        } else if (resChoice == 3) {
            int sellerPct = readIntInput("Enter percentage to award Seller (0-100): ");
            if (sellerPct < 0 || sellerPct > 100) {
                System.out.println("Error: Percentage must be between 0 and 100.");
                return;
            }
            escrowEngine.resolveDisputeSplit(contractId, sellerPct);
            System.out.println("SUCCESS! Dispute resolved with " + sellerPct + "% Seller / " + (100 - sellerPct) + "% Buyer split.");
        } else {
            System.out.println("Invalid choice. Dispute resolution aborted.");
        }
    }

    private static void handleViewLedger() throws SQLException {
        System.out.println("=== AUDIT LEDGER LOG ===");
        List<LedgerEntry> entries = ledgerDAO.getAllEntries();
        if (entries.isEmpty()) {
            System.out.println("No ledger records found.");
            return;
        }

        System.out.printf("%-6s | %-19s | %-18s | %-10s | %-8s | %-10s | %-10s | %-30s%n",
                "ID", "Timestamp", "Action", "Contract", "User", "Amount", "Fee", "Description");
        System.out.println(
                "-----------------------------------------------------------------------------------------------------------------------------");
        for (LedgerEntry e : entries) {
            System.out.printf("%-6d | %-19s | %-18s | %-10s | %-8s | $%-9.2f | $%-9.2f | %-30s%n",
                    e.getEntryId(),
                    e.getTimestamp() != null ? e.getTimestamp().toString().substring(0, 19) : "N/A",
                    e.getAction(),
                    e.getContractId() > 0 ? "#" + e.getContractId() : "-",
                    e.getUserId() > 0 ? "#" + e.getUserId() : "-",
                    e.getAmount(),
                    e.getFee(),
                    e.getDescription());
        }
    }

    private static void handleViewPlatformRevenue() throws SQLException {
        System.out.println("=== PLATFORM REVENUE (TREASURY) ===");
        BigDecimal totalRevenue = treasuryDAO.getTotalRevenue();
        System.out.printf("Total Accumulated Platform Fees (2%%): $%.2f%n", totalRevenue);
    }

    private static void handleExportLedgerCsv() throws SQLException {
        System.out.println("=== EXPORT AUDIT LEDGER TO CSV ===");
        int contractId = readIntInput("Enter Contract ID to filter (or 0 to export ALL entries): ");

        List<LedgerEntry> entries = (contractId > 0)
                ? ledgerDAO.getEntriesByContractId(contractId)
                : ledgerDAO.getAllEntries();

        if (entries.isEmpty()) {
            System.out.println("No ledger entries found to export.");
            return;
        }

        String fileName = (contractId > 0)
                ? "ledger_contract_" + contractId + ".csv"
                : "ledger_export.csv";

        try {
            CsvExporter.exportLedgerToCsv(entries, fileName);
            System.out.println("SUCCESS! Exported " + entries.size() + " ledger entries to: " + fileName);
        } catch (IOException e) {
            System.out.println("[FILE ERROR] Failed to write CSV file: " + e.getMessage());
        }
    }

    private static void handleExportReport() throws SQLException {
        System.out.println("=== EXPORT CONTRACT REPORT (.TXT) ===");
        int contractId = readIntInput("Enter Contract ID: ");

        EscrowContract contract = contractDAO.findById(contractId);
        if (contract == null) {
            System.out.println("Error: Contract #" + contractId + " not found.");
            return;
        }

        List<LedgerEntry> entries = ledgerDAO.getEntriesByContractId(contractId);
        try {
            String fileName = ReportExporter.exportContractReport(contract, entries);
            System.out.println("SUCCESS! Report exported to: " + fileName);
        } catch (IOException e) {
            System.out.println("[FILE ERROR] Failed to write report file: " + e.getMessage());
        }
    }

    private static void handleReclaimExpiredContract() throws SQLException {
        System.out.println("=== RECLAIM EXPIRED / OVERDUE CONTRACT ===");
        int contractId = readIntInput("Enter Contract ID to reclaim: ");
        EscrowContract contract = contractDAO.findById(contractId);
        if (contract == null) {
            System.out.println("Error: Contract #" + contractId + " not found.");
            return;
        }

        BigDecimal remaining = contract.getLockedFunds();
        System.out.println("Contract #" + contractId + " | Status: " + contract.getStatus()
                + " | Locked Funds: $" + remaining);
        System.out.print("Confirm reclaiming remaining locked funds to Buyer? (y/n): ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Reclaim canceled.");
            return;
        }

        escrowEngine.reclaimExpiredContract(contractId);
        System.out.println("SUCCESS! Contract #" + contractId + " reclaimed. $" + remaining + " refunded to Buyer.");
    }

    private static LocalDate readOptionalDateInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(line);
            } catch (DateTimeParseException e) {
                System.out.println("Invalid date format. Please use YYYY-MM-DD (e.g., 2026-12-31) or press Enter to skip.");
            }
        }
    }

    private static int readIntInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Invalid integer number. Please try again.");
            }
        }
    }

    private static BigDecimal readBigDecimalInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                BigDecimal bd = new BigDecimal(line);
                if (bd.compareTo(BigDecimal.ZERO) < 0) {
                    System.out.println("Amount cannot be negative. Please enter a positive value.");
                    continue;
                }
                return bd;
            } catch (NumberFormatException e) {
                System.out.println("Invalid decimal amount. Please try again (e.g., 1500.50).");
            }
        }
    }
}
