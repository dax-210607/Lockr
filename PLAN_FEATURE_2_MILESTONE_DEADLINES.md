# PLAN — Feature 2: Milestone Deadlines & Auto-Expiry

## 1. Objective
Add **deadline tracking** (`due_date`) to individual milestones and an **auto-expiry reclaim** mechanism so that:
- Buyers and Sellers can agree on a target completion date (`YYYY-MM-DD`) for each milestone.
- Any unreleased milestone past its deadline is automatically flagged as **`OVERDUE`** when inspecting a contract.
- If a `FUNDED` contract has overdue unreleased milestones, the Buyer can reclaim the remaining locked escrow funds atomically, preventing funds from being trapped indefinitely when a Seller fails to deliver on time.

---

## 2. File-by-File Implementation Plan

### A. Database Layer (`schema.sql` & `src/db/DatabaseInitializer.java`)
1. **`schema.sql`**:
   - Add `due_date DATE NULL` to the `milestones` table definition:
     ```sql
     CREATE TABLE IF NOT EXISTS milestones (
         milestone_id INT NOT NULL,
         contract_id INT NOT NULL,
         title VARCHAR(255) NOT NULL,
         amount DECIMAL(15, 2) NOT NULL,
         released BOOLEAN NOT NULL DEFAULT FALSE,
         due_date DATE NULL,
         PRIMARY KEY (contract_id, milestone_id),
         FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE CASCADE
     );
     ```
2. **`src/db/DatabaseInitializer.java`**:
   - Update the `CREATE TABLE IF NOT EXISTS milestones` statement to include `due_date DATE NULL`.
   - Add a safe migration for existing databases:
     ```java
     try {
         stmt.executeUpdate("ALTER TABLE milestones ADD COLUMN due_date DATE NULL;");
     } catch (SQLException ignored) {
         // Column already exists
     }
     ```

---

### B. Domain Model Layer (`src/MODEL/Milestone.java`)
1. **Imports**: Add `import java.time.LocalDate;`.
2. **New Field**: `private LocalDate dueDate;` (nullable; `null` means no deadline).
3. **Constructors**:
   - Keep `public Milestone(int milestoneId, String title, BigDecimal amount)` and delegate to `this(milestoneId, title, amount, null)` for backward compatibility.
   - Add `public Milestone(int milestoneId, String title, BigDecimal amount, LocalDate dueDate)` to store `dueDate`.
4. **New Methods**:
   - `public LocalDate getDueDate()` — returns `dueDate`.
   - `public void setDueDate(LocalDate dueDate)` — sets `dueDate`.
   - `public boolean isOverdue()` — returns `!released && dueDate != null && LocalDate.now().isAfter(dueDate)`.
5. **`toString()`**: Append `, dueDate=<date>` when `dueDate != null`.

---

### C. Data Access Layer (`src/db/ContractDAO.java`)
1. **`addMilestone(Connection con, int contractId, Milestone milestone)`**:
   - Update SQL to:
     `INSERT INTO milestones (milestone_id, contract_id, title, amount, released, due_date) VALUES (?, ?, ?, ?, ?, ?)`
   - Bind parameter 6:
     ```java
     if (milestone.getDueDate() != null) {
         ps.setDate(6, java.sql.Date.valueOf(milestone.getDueDate()));
     } else {
         ps.setNull(6, java.sql.Types.DATE);
     }
     ```
2. **`findById(Connection con, int contractId)`**:
   - Update milestone `SELECT` query to:
     `SELECT milestone_id, title, amount, released, due_date FROM milestones WHERE contract_id = ? ORDER BY milestone_id ASC`
   - Hydrate `dueDate`:
     ```java
     java.sql.Date sqlDate = rsMilestone.getDate("due_date");
     Milestone m = new Milestone(
         rsMilestone.getInt("milestone_id"),
         rsMilestone.getString("title"),
         rsMilestone.getBigDecimal("amount"),
         sqlDate != null ? sqlDate.toLocalDate() : null
     );
     ```

---

### D. Service Layer (`src/service/EscrowEngine.java`)
1. **New Method**: `public void reclaimExpiredContract(int contractId) throws SQLException`
2. **Transaction Flow**:
   - Open `Connection` and set `con.setAutoCommit(false)`.
   - Fetch contract via `contractDAO.findById(con, contractId)`. Throw `IllegalArgumentException` if null.
   - Validate `contract.getStatus() == ContractStatus.FUNDED`. Throw `IllegalStateException` otherwise.
   - Loop through `contract.getMilestones()` and check if at least one milestone has `m.isOverdue() == true`. If none are overdue, throw `IllegalStateException`.
   - Read `remainingFunds = contract.getLockedFunds()`.
   - Fetch Buyer via `userDAO.findById(con, contract.getBuyer().getUserId())`, call `buyer.deposit(remainingFunds)`, and persist via `userDAO.updateBalance(...)`.
   - Set `contract.setLockedFunds(BigDecimal.ZERO)` and `contract.setStatus(ContractStatus.COMPLETED)`, and persist via `contractDAO.updateLockedFunds(...)` and `contractDAO.updateStatus(...)`.
   - Record audit log via `ledgerDAO.recordEntry(con, contractId, buyer.getUserId(), "AUTO_EXPIRE_REFUND", remainingFunds, BigDecimal.ZERO, ...)`.
   - Call `con.commit()`. On any exception, call `con.rollback()`.

---

### E. Presentation Layer (`src/main.java`)
1. **Imports**: Add `java.time.LocalDate` and `java.time.format.DateTimeParseException`.
2. **`handleCreateContract()`**:
   - After reading `amount`, call `readOptionalDateInput("  Due Date (YYYY-MM-DD, or press Enter to skip): ")` and pass `dueDate` to `new Milestone(milestoneId, title, amount, dueDate)`.
3. **`handleViewContracts()`**:
   - Display `[OVERDUE ]` instead of `[PENDING ]` when `m.isOverdue()` is `true`, and append `| Due: <date>` if `m.getDueDate() != null`.
4. **Menu & Handler**:
   - Add `12. Reclaim Expired/Overdue Contract` to `printMenu()` and `switch (choice)`.
   - Add `handleReclaimExpiredContract()` calling `escrowEngine.reclaimExpiredContract(contractId)`.
   - Add `readOptionalDateInput(String prompt)` helper using `LocalDate.parse()`.

---

## 3. Verification Plan
- Compile all Java files with `javac`.
- Create a contract with a past due date (e.g., `2025-01-01`), fund it, verify `[OVERDUE]` appears in Option 5, run Option 12 to reclaim funds, and verify Buyer balance + `ledger` entry.
