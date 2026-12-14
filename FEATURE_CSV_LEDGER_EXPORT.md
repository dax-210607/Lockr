# FEATURE: Export Audit Ledger to CSV (`ledger_export.csv`)

This feature adds **CSV spreadsheet export** for the LOCKR financial audit ledger, allowing users to export either the entire `ledger` table or a single contract's audit history into a `.csv` file that opens directly in Excel or Google Sheets.

---

## 1. What It Does
- Prompts the user for a Contract ID (or `0` to export all ledger entries).
- Queries the matching `LedgerEntry` records from MySQL via `LedgerDAO`.
- Writes a properly formatted, RFC-4180-safe `.csv` file (`ledger_export.csv` or `ledger_contract_<id>.csv`) with headers:
  `Entry_ID,Timestamp,Action,Contract_ID,User_ID,Amount,Fee,Description`

---

## 2. Changes Made Across the Codebase

| Layer | File | Change Summary |
| :--- | :--- | :--- |
| **Service / Utility** | `src/service/CsvExporter.java` *(New)* | Created CSV writer utility with `exportLedgerToCsv()` and `escapeCsv()`. |
| **CLI** | `src/main.java` | Added **Option 12: Export Audit Ledger to CSV** and `handleExportLedgerCsv()`. |

---

## 3. Detailed Code Breakdown

### A. `service.CsvExporter` (`src/service/CsvExporter.java`)

#### Imports & Purpose
- `import MODEL.LedgerEntry;` — Domain model representing each audit log row.
- `import java.io.FileWriter;` — Character output stream for creating/overwriting `.csv` files on disk.
- `import java.io.PrintWriter;` — Wraps `FileWriter` to provide convenient `println()` and `printf()` formatting.
- `import java.io.IOException;` — Checked exception thrown if file creation or writing fails.
- `import java.util.List;` — Holds the list of `LedgerEntry` objects to export.

#### Functions
1. **`public static String exportLedgerToCsv(List<LedgerEntry> entries, String fileName) throws IOException`**
   - **Purpose:** Opens `fileName` using `try-with-resources`, writes the CSV header row, iterates over `entries`, formats each row, and returns `fileName`.
2. **`private static String escapeCsv(String value)`**
   - **Purpose:** Escapes strings containing commas (`,`), double quotes (`"`), or newlines (`\n`) by wrapping them in double quotes and doubling any internal quotes (`""`), preventing broken columns in Excel.

---

### B. `main.java` (`src/main.java`)
- **Added Imports:** `service.CsvExporter`, `java.io.IOException`.
- **Menu Update:** Added `12. Export Audit Ledger to CSV` and updated `switch (choice)` and `readIntInput("Select an option (0-12): ")`.
- **Added `handleExportLedgerCsv()`**:
  - Reads `contractId` (`0` for all, `> 0` for a specific contract).
  - Fetches entries via `ledgerDAO.getAllEntries()` or `ledgerDAO.getEntriesByContractId(contractId)`.
  - Calls `CsvExporter.exportLedgerToCsv(entries, fileName)` and handles `IOException` gracefully.

---

## 4. Java Features Used & Their Theory

1. **Java File I/O (`FileWriter` + `PrintWriter`)**
   - *Theory:* `FileWriter` writes characters to a file on disk, while `PrintWriter` decorates it (Decorator Pattern) with formatted printing (`printf`, `println`).
2. **`try-with-resources` (`AutoCloseable`)**
   - *Theory:* Automatically flushes and closes `PrintWriter` and `FileWriter` when the `try` block exits, ensuring no data is lost in buffers and no file handles leak.
3. **Checked Exception Handling (`IOException`)**
   - *Theory:* File operations can fail due to disk permissions or locked files, so Java enforces handling `IOException` at compile time.
4. **CSV Escaping**
   - *Theory:* Because descriptions may contain commas (e.g., `"Payout: 2940.00, Fee: 60.00"`), wrapping fields in quotes prevents spreadsheet parsers from splitting one description across multiple columns.
