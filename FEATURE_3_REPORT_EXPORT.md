# FEATURE 3: Text Report Export (`.txt` Receipt)

This feature enables **LOCKR** users to export a complete, human-readable `.txt` receipt for any escrow contract, containing contract metadata, milestone breakdown, and the full chronological audit ledger history.

---

## 1. What It Does
- Prompts the user for a `Contract ID` from the main CLI menu (**Option 13**).
- Fetches the `EscrowContract` (with Buyer, Seller, and Milestones) via `ContractDAO.findById()` and its audit history via `LedgerDAO.getEntriesByContractId()`.
- Writes a formatted `.txt` report (`contract_<id>_report.txt`) in the project root using `ReportExporter.exportContractReport()`.

---

## 2. Changes Made Across the Codebase

| Layer | File | Change Summary |
| :--- | :--- | :--- |
| **Service / Utility** | `src/service/ReportExporter.java` *(New)* | Created `.txt` receipt formatter and exporter with `exportContractReport()`. |
| **CLI** | `src/main.java` | Added **Option 13: Export Contract Report (.txt)** and `handleExportReport()`. |

---

## 3. Detailed Code Breakdown

### A. `service.ReportExporter` (`src/service/ReportExporter.java`)
- **`public static String exportContractReport(EscrowContract contract, List<LedgerEntry> entries) throws IOException`**
  - Validates that `contract` is non-null (throws `IllegalArgumentException` otherwise).
  - Builds the output filename `contract_<contractId>_report.txt` and formats the current timestamp via `DateTimeFormatter`.
  - Uses `try-with-resources` with `PrintWriter` wrapping `FileWriter` to write:
    1. **Report Header** (`Contract ID`, `Generated At`)
    2. **Contract Summary** (`Status`, `Buyer`, `Seller`, `Locked Funds`, `Total Value`)
    3. **Milestones Breakdown** (`ID`, `Title`, `Amount`, `Status`)
    4. **Audit Ledger History** (`Timestamp`, `Action`, `User`, `Amount`, `Fee`, `Description`)
  - Returns the generated file name.

### B. `main.java` (`src/main.java`)
- **Added Import:** `service.ReportExporter`.
- **Menu Update:** Added `13. Export Contract Report (.txt)` and updated `readIntInput("Select an option (0-13): ")` and `switch (choice)`.
- **Added `handleExportReport()`:** Looks up the contract and its ledger entries, invokes `ReportExporter.exportContractReport(contract, entries)`, and handles `IOException` gracefully.
