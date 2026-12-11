# FEATURE 1: Platform Revenue / Treasury Tracking

This feature upgrades **LOCKR** so that the 2% platform fee deducted during milestone payouts and seller-favored dispute resolutions is not only recorded in the `ledger` audit log, but also **actively accumulated** in a dedicated `platform_treasury` table in MySQL.

---

## 1. What It Does
Whenever funds are released to a Seller (`releaseMilestone` or `resolveDispute(..., false)`), LOCKR calculates a 2% platform fee. With this feature:
- The 2% fee is atomically added to the `platform_treasury` table inside the **same JDBC transaction** as the Seller's payout.
- If the transaction fails and rolls back, the treasury balance is also rolled back—preventing phantom revenue.
- Administrators/users can view the total accumulated platform revenue from the main CLI menu (**Option 11**).

---

## 2. Changes Made Across the Codebase

| Layer | File | Change Summary |
| :--- | :--- | :--- |
| **Database** | `schema.sql` & `src/db/DatabaseInitializer.java` | Added `platform_treasury` table and initialized row `treasury_id = 1` with `0.00`. |
| **DAO** | `src/db/TreasuryDAO.java` *(New)* | Created DAO to atomically increment and query `total_revenue`. |
| **Service** | `src/service/EscrowEngine.java` | Injected `TreasuryDAO` and called `treasuryDAO.addRevenue(con, platformFee)` in `releaseMilestone()` and `resolveDispute()`. |
| **CLI** | `src/main.java` | Added `TreasuryDAO` instance, **Option 11: View Platform Revenue**, and `handleViewPlatformRevenue()`. |

---

## 3. Detailed Code Breakdown

### A. `db.TreasuryDAO` (`src/db/TreasuryDAO.java`)

#### Imports & Purpose
- `import java.math.BigDecimal;` — Ensures exact decimal arithmetic for accumulated currency without floating-point rounding errors.
- `import java.sql.Connection;` — Represents an active JDBC database session (supports shared transactions).
- `import java.sql.PreparedStatement;` — Precompiled SQL statement that prevents SQL injection and safely binds `BigDecimal` parameters.
- `import java.sql.ResultSet;` — Holds the tabular result returned by `SELECT total_revenue`.
- `import java.sql.SQLException;` — Propagates database errors so `EscrowEngine` can trigger a rollback.

#### Functions
1. **`public void addRevenue(BigDecimal amount) throws SQLException`**
   - **Purpose:** Standalone wrapper that opens a connection via `DBconnection.getConnection()` and delegates to `addRevenue(con, amount)`.
2. **`public void addRevenue(Connection con, BigDecimal amount) throws SQLException`**
   - **Purpose:** Atomically adds `amount` to `total_revenue` for `treasury_id = 1` using the caller's `Connection`.
   - **Guard:** Returns early if `amount == null || amount <= 0`.
   - **SQL:** `UPDATE platform_treasury SET total_revenue = total_revenue + ? WHERE treasury_id = 1`
   - **Fallback:** If `rows == 0` (row missing), inserts `(1, amount)` into `platform_treasury`.
3. **`public BigDecimal getTotalRevenue() throws SQLException`** & **`getTotalRevenue(Connection con)`**
   - **Purpose:** Queries `SELECT total_revenue FROM platform_treasury WHERE treasury_id = 1` and returns the current treasury balance (or `BigDecimal.ZERO` if not found).

---

### B. `service.EscrowEngine` (`src/service/EscrowEngine.java`)
- **Added Import:** `import db.TreasuryDAO;`
- **Added Field:** `private final TreasuryDAO treasuryDAO;` (initialized in both constructors).
- **Updated `releaseMilestone(int contractId, int milestoneId)`:**
  - After crediting `sellerPayout` to the Seller, calls `treasuryDAO.addRevenue(con, platformFee);` before `con.commit()`.
- **Updated `resolveDispute(int contractId, boolean refundBuyer)`:**
  - In the `else` branch (awarding Seller), calls `treasuryDAO.addRevenue(con, platformFee);` before `con.commit()`.

---

### C. `main.java` (`src/main.java`)
- **Added Import:** `import db.TreasuryDAO;`
- **Added Field:** `private static final TreasuryDAO treasuryDAO = new TreasuryDAO();`
- **Updated `printMenu()` & `switch (choice)`:** Extended menu range from `0-10` to `0-11` and routed `case 11` to `handleViewPlatformRevenue()`.
- **Added `handleViewPlatformRevenue()`:** Calls `treasuryDAO.getTotalRevenue()` and prints the formatted dollar total.

---

### D. MySQL `platform_treasury` Table (`schema.sql` & `DatabaseInitializer.java`)
```sql
CREATE TABLE IF NOT EXISTS platform_treasury (
    treasury_id INT PRIMARY KEY,
    total_revenue DECIMAL(15, 2) NOT NULL DEFAULT 0.00
);
INSERT IGNORE INTO platform_treasury (treasury_id, total_revenue) VALUES (1, 0.00);
```

---

## 4. Java Features Used & Their Theory

1. **ACID Transactions & Connection Passing (`Connection`, `setAutoCommit(false)`, `commit()`, `rollback()`)**
   - *Theory:* In financial systems, debiting a contract, crediting a seller, and crediting the platform treasury must happen **atomically** (all succeed or all fail). Passing the same `Connection` object to `userDAO`, `ContractDAO`, `LedgerDAO`, and `TreasuryDAO` ensures all SQL statements share one transaction boundary.
2. **Method Overloading**
   - *Theory:* `TreasuryDAO` provides both `addRevenue(BigDecimal)` and `addRevenue(Connection, BigDecimal)`. This keeps the DAO flexible for both standalone calls and multi-step service transactions.
3. **`try-with-resources` (`AutoCloseable`)**
   - *Theory:* Used in `TreasuryDAO` for `Connection`, `PreparedStatement`, and `ResultSet`. Java automatically closes these resources when the `try` block exits, preventing database connection leaks.
4. **`java.math.BigDecimal`**
   - *Theory:* Standard `double`/`float` types use binary floating-point, which cannot represent base-10 decimals like `0.02` exactly. `BigDecimal` provides exact base-10 arithmetic required for financial ledgers.
5. **`PreparedStatement` Parameter Binding**
   - *Theory:* Using `?` placeholders (`ps.setBigDecimal(1, amount)`) separates SQL structure from data, preventing SQL injection and letting the database cache query plans.
