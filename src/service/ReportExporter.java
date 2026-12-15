package service;

import MODEL.EscrowContract;
import MODEL.LedgerEntry;
import MODEL.Milestone;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Utility class for exporting human-readable .txt escrow contract receipts.
 */
public class ReportExporter {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Exports a formatted text report for an escrow contract and its audit ledger entries.
     *
     * @param contract the escrow contract to summarize
     * @param entries  the audit ledger entries associated with the contract
     * @return the generated report file name
     * @throws IOException              if writing the file fails
     * @throws IllegalArgumentException if contract is null
     */
    public static String exportContractReport(EscrowContract contract, List<LedgerEntry> entries) throws IOException {
        if (contract == null) {
            throw new IllegalArgumentException("Cannot export report: contract cannot be null.");
        }

        String fileName = "contract_" + contract.getContractId() + "_report.txt";
        String generatedAt = LocalDateTime.now().format(TIMESTAMP_FORMATTER);

        try (PrintWriter out = new PrintWriter(new FileWriter(fileName))) {
            writeHeader(out, contract.getContractId(), generatedAt);
            writeContractSummary(out, contract);
            writeMilestonesSection(out, contract.getMilestones());
            writeLedgerSection(out, entries);
            out.println("================================================================================");
            out.println("                         END OF LOCKR ESCROW REPORT                             ");
            out.println("================================================================================");
        }

        return fileName;
    }

    private static void writeHeader(PrintWriter out, int contractId, String generatedAt) {
        out.println("================================================================================");
        out.println("                        LOCKR ESCROW CONTRACT REPORT                            ");
        out.println("================================================================================");
        out.println("Contract ID   : #" + contractId);
        out.println("Generated At  : " + generatedAt);
        out.println();
    }

    private static void writeContractSummary(PrintWriter out, EscrowContract contract) {
        out.println("--------------------------------------------------------------------------------");
        out.println("1. CONTRACT SUMMARY");
        out.println("--------------------------------------------------------------------------------");
        out.printf("Contract ID   : #%d%n", contract.getContractId());
        out.printf("Status        : %s%n", contract.getStatus());
        out.printf("Buyer         : %s (User ID: #%d)%n",
                contract.getBuyer().getName(), contract.getBuyer().getUserId());
        out.printf("Seller        : %s (User ID: #%d)%n",
                contract.getSeller().getName(), contract.getSeller().getUserId());
        out.printf("Locked Funds  : $%.2f%n", contract.getLockedFunds());
        out.printf("Total Value   : $%.2f%n", contract.getTotalContractValue());
        out.println();
    }

    private static void writeMilestonesSection(PrintWriter out, List<Milestone> milestones) {
        out.println("--------------------------------------------------------------------------------");
        out.println("2. MILESTONES BREAKDOWN");
        out.println("--------------------------------------------------------------------------------");
        if (milestones == null || milestones.isEmpty()) {
            out.println("  (No milestones defined for this contract)");
            out.println();
            return;
        }

        out.printf("%-6s | %-32s | %-14s | %-10s%n", "ID", "Title", "Amount", "Status");
        out.println("--------------------------------------------------------------------------------");
        for (Milestone m : milestones) {
            out.printf("%-6d | %-32s | $%-13.2f | %-10s%n",
                    m.getMilestoneId(),
                    truncate(m.getTitle(), 32),
                    m.getAmount(),
                    m.isReleased() ? "RELEASED" : "PENDING");
        }
        out.println();
    }

    private static void writeLedgerSection(PrintWriter out, List<LedgerEntry> entries) {
        out.println("--------------------------------------------------------------------------------");
        out.println("3. AUDIT LEDGER HISTORY");
        out.println("--------------------------------------------------------------------------------");
        if (entries == null || entries.isEmpty()) {
            out.println("  (No audit ledger entries recorded for this contract)");
            out.println();
            return;
        }

        out.printf("%-19s | %-18s | %-6s | %-11s | %-10s | %s%n",
                "Timestamp", "Action", "User", "Amount", "Fee", "Description");
        out.println("--------------------------------------------------------------------------------");
        for (LedgerEntry e : entries) {
            String ts = e.getTimestamp() != null
                    ? e.getTimestamp().toString().substring(0, Math.min(19, e.getTimestamp().toString().length()))
                    : "N/A";
            String userCol = e.getUserId() > 0 ? "#" + e.getUserId() : "-";
            String desc = e.getDescription() != null ? e.getDescription() : "";
            out.printf("%-19s | %-18s | %-6s | $%-10.2f | $%-9.2f | %s%n",
                    ts,
                    e.getAction(),
                    userCol,
                    e.getAmount(),
                    e.getFee(),
                    desc);
        }
        out.println();
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }
}
