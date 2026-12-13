# PLAN — Feature 3: Text Report Export (`.txt` Receipt)

## 1. Objective
Enable users to export a **complete, human-readable `.txt` report** for any escrow contract, containing:
- Contract metadata (ID, status, Buyer, Seller, locked funds, total value).
- Full milestone breakdown (ID, title, amount, release status, due date if present).
- Complete chronological audit `ledger` history for that contract.

This provides offline proof/receipts of escrow agreements and demonstrates Java File I/O (`FileWriter` / `PrintWriter`) alongside JDBC.

---

## 2. File-by-File Implementation Plan

### A. Database Layer
- **No changes required.** This feature is read-only and reuses `ContractDAO.findById()` and `LedgerDAO.getEntriesByContractId()`.

---

### B. Service / Utility Layer (`src/service/ReportExporter.java` — *New File*)
1. **Package & Imports**:
   - `package service;`
   - `import MODEL.EscrowContract;`
   - `import MODEL.LedgerEntry;`
   - `import MODEL.Milestone;`
   - `import java.io.FileWriter;`
   - `import java.io.IOException;`
   - `import java.io.PrintWriter;`
   - `import java.time.LocalDateTime;`
   - `import java.time.format.DateTimeFormatter;`
   - `import java.util.List;`
2. **Method**:
   - `public static String exportContractReport(EscrowContract contract, List<LedgerEntry> entries) throws IOException`
   - **Validation**: Throw `IllegalArgumentException` if `contract == null`.
   - **File Naming**: `String fileName = "contract_" + contract.getContractId() + "_report.txt";`
   - **Writing Logic (`try-with-resources`)**:
     ```java
     try (PrintWriter out = new PrintWriter(new FileWriter(fileName))) {
         // 1. Report Header + Generated Timestamp
         // 2. Contract Summary (ID, Status, Buyer, Seller, Locked Funds, Total Value)
         // 3. Milestones Table (ID, Title, Amount, Status)
         // 4. Audit Ledger History (Timestamp, Action, User, Amount, Fee, Description)
     }
     return fileName;
     ```

---

### C. Presentation Layer (`src/main.java`)
1. **Imports**:
   - Add `import java.io.IOException;`
   - Add `import service.ReportExporter;`
2. **Menu Update**:
   - Add `Export Contract Report (.txt)` to `printMenu()`.
   - Update `switch (choice)` and `readIntInput()` range.
3. **New Handler (`handleExportReport()`)**:
   - Prompt for `Contract ID`.
   - Fetch `EscrowContract contract = contractDAO.findById(contractId);` (print error and return if `null`).
   - Fetch `List<LedgerEntry> entries = ledgerDAO.getEntriesByContractId(contractId);`.
   - Call `String fileName = ReportExporter.exportContractReport(contract, entries);`.
   - Print `"SUCCESS! Report exported to: " + fileName`.
   - Catch `IOException` cleanly if disk write fails.

---

## 3. Verification Plan
- Compile all Java files with `javac`.
- Run the CLI, select the Export Report option for an existing contract, and verify that `contract_<id>_report.txt` is created in the project root with accurate contract, milestone, and ledger details.
