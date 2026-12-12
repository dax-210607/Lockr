# FEATURE 2: Milestone Deadlines & Auto-Expiry

This feature adds **deadline tracking** (`due_date`) to individual milestones and an **auto-expiry reclaim** mechanism so Buyers can atomically recover remaining locked escrow funds when a `FUNDED` contract has overdue unreleased milestones.

---

## 1. What It Does
- Allows Buyers and Sellers to specify an optional target completion date (`YYYY-MM-DD`) for each milestone during contract creation.
- Flags any unreleased milestone past its deadline as **`OVERDUE`** when viewing contract details in the CLI (**Option 5**).
- Allows the Buyer to reclaim remaining locked funds on a `FUNDED` contract with at least one overdue milestone via **Option 14: Reclaim Expired/Overdue Contract**.
- Credits the remaining locked funds back to the Buyer inside an atomic JDBC transaction, zeroes `locked_funds`, marks the contract `COMPLETED`, and logs an `AUTO_EXPIRE_REFUND` entry in `ledger`.

---

## 2. Changes Made Across the Codebase

| Layer | File | Change Summary |
| :--- | :--- | :--- |
| **Database** | `schema.sql` & `src/db/DatabaseInitializer.java` | Added nullable `due_date DATE NULL` column to `milestones` plus safe `ALTER TABLE` migration for existing databases. |
| **Model** | `src/MODEL/Milestone.java` | Added `LocalDate dueDate`, backward-compatible constructors, `getDueDate()`/`setDueDate()`, `isOverdue()`, and updated `toString()`. |
| **DAO** | `src/db/ContractDAO.java` | Updated `addMilestone()` and `findById()` to persist and hydrate `due_date`. |
| **Service** | `src/service/EscrowEngine.java` | Added `reclaimExpiredContract(int contractId)` with atomic refund and audit logging. |
| **CLI** | `src/main.java` | Added optional due date prompt in `handleCreateContract()`, `[OVERDUE ]` display in `handleViewContracts()`, **Option 14**, `handleReclaimExpiredContract()`, and `readOptionalDateInput()`. |

---

## 3. Detailed Code Breakdown

### A. `MODEL.Milestone` (`src/MODEL/Milestone.java`)
- **`public Milestone(int milestoneId, String title, BigDecimal amount)`**: Preserved for backward compatibility; delegates to `this(milestoneId, title, amount, null)`.
- **`public Milestone(int milestoneId, String title, BigDecimal amount, LocalDate dueDate)`**: Initializes `dueDate` (nullable; `null` indicates no deadline).
- **`public boolean isOverdue()`**: Returns `!released && dueDate != null && LocalDate.now().isAfter(dueDate)`.

### B. `db.ContractDAO` (`src/db/ContractDAO.java`)
- **`addMilestone(Connection con, int contractId, Milestone milestone)`**: Inserts `due_date` using `java.sql.Date.valueOf(milestone.getDueDate())` or `ps.setNull(6, java.sql.Types.DATE)`.
- **`findById(Connection con, int contractId)`**: Reads `due_date` with `rsMilestone.getDate("due_date")` and converts non-null values via `sqlDate.toLocalDate()`.

### C. `service.EscrowEngine` (`src/service/EscrowEngine.java`)
- **`public void reclaimExpiredContract(int contractId) throws SQLException`**:
  - Validates that the contract exists and has `ContractStatus.FUNDED`.
  - Verifies that at least one milestone has `m.isOverdue() == true`.
  - Refunds `remainingFunds` to the Buyer (`buyer.deposit(...)` and `userDAO.updateBalance(...)`) when greater than zero.
  - Updates `locked_funds` to `0.00` and status to `ContractStatus.COMPLETED`.
  - Records `AUTO_EXPIRE_REFUND` in `ledger` and commits (or rolls back on any failure).

### D. `main.java` (`src/main.java`)
- **`handleCreateContract()`**: Calls `readOptionalDateInput("  Due Date (YYYY-MM-DD, or press Enter to skip): ")` for each milestone.
- **`handleViewContracts()`**: Displays `[OVERDUE ]` for overdue milestones and appends `| Due: <date>` when `dueDate` is set.
- **`handleReclaimExpiredContract()`**: Prompts for Contract ID and confirmation, then invokes `escrowEngine.reclaimExpiredContract(contractId)`.

---

## 4. Java Features Used & Their Theory

1. **`java.time.LocalDate` & `DateTimeParseException`**
   - *Theory:* `LocalDate` provides an immutable, timezone-free calendar date representation (`YYYY-MM-DD`), while `DateTimeParseException` allows strict validation of user-entered deadline strings in the CLI.
2. **Constructor Chaining (`this(...)`)**
   - *Theory:* Delegating the 3-argument `Milestone` constructor to the 4-argument constructor avoids duplicating validation logic and preserves compatibility with existing callers such as `TestSystem`.
3. **JDBC `DATE` <-> `LocalDate` Bridging**
   - *Theory:* `java.sql.Date.valueOf(localDate)` and `sqlDate.toLocalDate()` cleanly convert between SQL `DATE` columns and modern `java.time.LocalDate` objects while handling `NULL` values via `PreparedStatement.setNull`.
4. **ACID Transaction Boundaries**
   - *Theory:* Reclaiming expired escrow funds updates Buyer balance, contract status, locked funds, and the audit ledger inside a single `setAutoCommit(false)` transaction so partial failures roll back cleanly.
