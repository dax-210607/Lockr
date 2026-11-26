# MODULE 4: Audit Ledger & Interactive Console CLI

Module 4 completes the **LOCKR** escrow system by adding an immutable audit trail (`MODEL.LedgerEntry` and `db.LedgerDAO`), the relational `ledger` table in MySQL, and an interactive command-line interface (`main.java`) powered by `java.util.Scanner`.

---

## Scope 1: `MODEL.LedgerEntry`

### 1. What It Does
`LedgerEntry` represents an immutable financial audit log record in LOCKR. Every critical action—such as creating accounts, depositing money, funding contracts, paying out milestones, or resolving disputes—produces an audit entry capturing the exact amounts, fees, timestamps, and participant IDs.

### 2. Overall Code Explanation

#### Imports Made & Purpose
- `import java.math.BigDecimal;`  
  **Purpose:** Accurately represents monetary values and fees without floating-point errors.
- `import java.sql.Timestamp;`  
  **Purpose:** Captures the exact SQL database timestamp when the event was recorded.

#### Variables & Fields Defined
- `private final int entryId`: Unique auto-increment primary key identifier from the database.
- `private final int contractId`: The associated contract ID (or 0 if not tied to a contract).
- `private final int userId`: The associated user ID (or 0 if not tied to a single user).
- `private final String action`: The event type code (e.g. `CREATE_USER`, `DEPOSIT`, `FUND_CONTRACT`, `RELEASE_MILESTONE`, `RAISE_DISPUTE`, `RESOLVE_DISPUTE`).
- `private final BigDecimal amount`: The primary monetary value involved in the transaction.
- `private final BigDecimal fee`: The platform fee deducted (if applicable).
- `private final String description`: Human-readable summary of the action and context.
- `private final Timestamp timestamp`: Server timestamp when the event occurred.

#### Constructors & Functions
1. **`public LedgerEntry(...)`**
   - **Purpose:** Full-field constructor used by `LedgerDAO` when mapping database result sets into memory.
   - **Null-safety:** Sets `amount` and `fee` to `BigDecimal.ZERO` if null is passed.

2. **Getters:**
   - `getEntryId()`, `getContractId()`, `getUserId()`, `getAction()`, `getAmount()`, `getFee()`, `getDescription()`, `getTimestamp()`
   - **Purpose:** Accessors for reporting and tabular CLI rendering.

3. **`public String toString()`**
   - **Purpose:** Formats the audit entry as a single-line summary string.

---

## Scope 2: `db.LedgerDAO`

### 1. What It Does
`LedgerDAO` encapsulates all database operations for the `ledger` table. It provides insert methods compatible with transactional connection passing, and query methods to inspect the audit log.

### 2. Overall Code Explanation

#### Imports Made & Purpose
- `import MODEL.LedgerEntry;` — Domain model.
- `import java.math.BigDecimal;` — Precision decimal values.
- `import java.sql.*;` — JDBC interfaces (`Connection`, `PreparedStatement`, `ResultSet`, `SQLException`, `Timestamp`).
- `import java.util.ArrayList;` and `import java.util.List;` — For returning lists of entries.

#### Functions

1. **`recordEntry(int contractId, int userId, String action, BigDecimal amount, BigDecimal fee, String description)`**
   - **Purpose:** Standalone logging method; gets connection and delegates to overloaded transactional method.

2. **`recordEntry(Connection con, int contractId, int userId, String action, BigDecimal amount, BigDecimal fee, String description)`**
   - **Purpose:** Inserts an audit log entry into the MySQL `ledger` table within a given active transaction.
   - **SQL:**
     ```sql
     INSERT INTO ledger (contract_id, user_id, action, amount, fee, description) VALUES (?, ?, ?, ?, ?, ?)
     ```
   - **Logic:** Handles nullable foreign keys (`contract_id` and `user_id` use `ps.setNull(...)` if <= 0).

3. **`getEntriesByContractId(int contractId)` & `getEntriesByContractId(Connection con, int contractId)`**
   - **Purpose:** Returns all audit logs associated with a specific contract ordered chronologically (`entry_id ASC`).

4. **`getAllEntries()` & `getAllEntries(Connection con)`**
   - **Purpose:** Queries the entire audit log from MySQL ordered by `entry_id ASC`.

5. **`private LedgerEntry mapResultSetToEntry(ResultSet rs)`**
   - **Purpose:** Helper method to extract columns from `ResultSet` and construct a `LedgerEntry` instance.

---

## Scope 3: MySQL `ledger` Table

### 1. What It Does
The `ledger` table serves as the append-only financial audit log for LOCKR.

### 2. SQL DDL Definition
```sql
CREATE TABLE IF NOT EXISTS ledger (
    entry_id INT AUTO_INCREMENT PRIMARY KEY,
    contract_id INT NULL,
    user_id INT NULL,
    action VARCHAR(50) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    fee DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE SET NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL
);
```

### 3. Column Details
- `entry_id` (`INT AUTO_INCREMENT PRIMARY KEY`): Unique audit log sequence number.
- `contract_id` (`INT NULL`): Foreign key to `contracts.contract_id` (`ON DELETE SET NULL` ensures audit trail survives contract deletion).
- `user_id` (`INT NULL`): Foreign key to `users.user_id` (`ON DELETE SET NULL`).
- `action` (`VARCHAR(50)`): Identifies the action type.
- `amount` (`DECIMAL(15, 2)`): Monetary value of the transaction.
- `fee` (`DECIMAL(15, 2)`): Fee portion of the transaction.
- `description` (`TEXT`): Full human-readable context.
- `created_at` (`TIMESTAMP DEFAULT CURRENT_TIMESTAMP`): Accurate timestamp generated by MySQL server.

---

## Scope 4: Interactive Console CLI (`main.java`)

### 1. What It Does
`main.java` delivers an interactive command-line interface (CLI) with a user-friendly menu driven by `Scanner(System.in)`. It connects the user to all underlying services (User management, Contract creation, EscrowEngine funding and payouts with fee math, Dispute resolution, and Audit log inspection) while gracefully catching and displaying errors.

### 2. Overall Code Explanation

#### Imports Made & Purpose
- `import EXCEPTIONS.InsufficientFundsException;` — Catches and reports fund shortages without program termination.
- `import MODEL.*;` (`ContractStatus`, `EscrowContract`, `LedgerEntry`, `Milestone`, `user`) — Accesses domain entities.
- `import db.*;` (`ContractDAO`, `LedgerDAO`, `userDAO`) — Direct database access.
- `import service.EscrowEngine;` — Executes core escrow business operations.
- `import java.math.BigDecimal;` — Formats and parses currency inputs.
- `import java.sql.SQLException;` — Catches database errors.
- `import java.util.*;` (`List`, `Scanner`) — Standard utilities for input parsing and lists.

#### Static Variables & Singletons Defined
- `private static final Scanner scanner = new Scanner(System.in);`  
  **Purpose:** Reads user keystrokes from the terminal.
- `private static final userDAO userDAO = new userDAO();`  
  **Purpose:** DAO instance for user operations.
- `private static final ContractDAO contractDAO = new ContractDAO();`  
  **Purpose:** DAO instance for contracts and milestones.
- `private static final LedgerDAO ledgerDAO = new LedgerDAO();`  
  **Purpose:** DAO instance for audit ledger logging.
- `private static final EscrowEngine escrowEngine = new EscrowEngine(userDAO, contractDAO, ledgerDAO);`  
  **Purpose:** Escrow engine service configured with the above DAOs.

#### Functions Inside `main.java`

1. **`public static void main(String[] args)`**
   - **Purpose:** Entry point of the program.
   - **Startup Logic:** Automatically calls `db.DatabaseInitializer.initializeDatabase()` to create database `LOCKR` and all 4 tables (`users`, `contracts`, `milestones`, `ledger`) if they do not already exist on the local MySQL server.
   - **Interactive Loop:** Runs a `while(running)` loop printing the ASCII menu and routing user choices to handler methods.
   - **Error Handling:** Wraps execution in targeted catch blocks:
     - `InsufficientFundsException`: Prints clear rejected transaction message.
     - `IllegalStateException` / `IllegalArgumentException`: Displays business validation errors.
     - `SQLException`: Displays database errors.
     - General `Exception`: Catches unexpected issues without crashing the CLI.

2. **`printMenu()`**
   - **Purpose:** Prints formatted 10-option main menu to standard output.

3. **`handleCreateUser()`**
   - **Purpose:** Prompts for User ID, Name, and Initial Balance. Validates non-duplication and saves via `userDAO.createUser()`. Logs to ledger.

4. **`handleViewUsers()`**
   - **Purpose:** Queries and displays all registered users in a clean ASCII table with ID, Name, and formatted Balance.

5. **`handleDepositFunds()`**
   - **Purpose:** Prompts for User ID and Deposit Amount. Calls `user.deposit()` and updates the database via `userDAO.updateBalance()`. Logs to ledger.

6. **`handleCreateContract()`**
   - **Purpose:** Prompts for Contract ID, Buyer ID, and Seller ID. Validates that both users exist and are distinct. Then iteratively prompts for milestones (ID, Title, Amount). Creates contract and milestones via `contractDAO.createContract()`.

7. **`handleViewContracts()`**
   - **Purpose:** Displays all contracts with status, locked funds, and total value. Allows inspecting a specific contract ID to view all child milestones with their release status.

8. **`handleFundContract()`**
   - **Purpose:** Prompts for Contract ID and requests confirmation to lock funds. Calls `escrowEngine.fundContract(contractId)`, which handles atomic balance deduction and escrow locking.

9. **`handleReleaseMilestone()`**
   - **Purpose:** Prompts for Contract ID and Milestone ID. Previews the milestone amount, 2% platform fee, and net payout. On confirmation, calls `escrowEngine.releaseMilestone()`. If all milestones are finished, notifies the user that the contract is `COMPLETED`.

10. **`handleRaiseDispute()`**
    - **Purpose:** Prompts for Contract ID and a dispute reason string. Calls `escrowEngine.raiseDispute(contractId, reason)` to freeze payouts.

11. **`handleResolveDispute()`**
    - **Purpose:** Prompts for Contract ID and resolution option (1: Full refund to Buyer, or 2: Release to Seller minus 2% fee). Calls `escrowEngine.resolveDispute(contractId, refundBuyer)`.

12. **`handleViewLedger()`**
    - **Purpose:** Formats and prints the complete audit ledger table with timestamps, actions, contracts, users, amounts, and fees.

13. **`readIntInput(String prompt)`**
    - **Purpose:** Robust integer input reader that loops until a valid integer is entered, preventing `InputMismatchException` crashes.

14. **`readBigDecimalInput(String prompt)`**
    - **Purpose:** Robust decimal input reader that enforces valid number formats and prevents negative amounts.

---

## Scope 5: Automated Verification Suite (`TestSystem.java`) & Launch Scripts

### 1. What It Does
`TestSystem.java` is an automated end-to-end integration test runner that validates all 4 modules sequentially against MySQL without requiring manual menu clicks.

### 2. Verification Flow
1. **Connection Test:** Verifies JDBC connection and prints MySQL engine version.
2. **Schema Verification:** Ensures tables `users`, `contracts`, `milestones`, and `ledger` exist.
3. **Module 1 Test:** Inserts test buyer and seller, verifies balances, and tests `InsufficientFundsException` on overdraft.
4. **Module 2 Test:** Creates an escrow contract with 2 milestones ($3000.00 and $4000.00) via `ContractDAO` and verifies hydration.
5. **Module 3 Test:** 
   - Funds contract via `EscrowEngine.fundContract()` (locks $7000.00).
   - Releases milestone 1 via `EscrowEngine.releaseMilestone()` (tests 2% fee math: $60.00 fee, $2940.00 seller payout).
   - Raises a dispute via `EscrowEngine.raiseDispute()`.
   - Resolves the dispute via `EscrowEngine.resolveDispute()` with full refund ($4000.00) to the buyer.
6. **Module 4 Test:** Queries `LedgerDAO` to confirm all 4 audit log events were recorded chronologically with exact amounts, fees, and timestamps.
7. **Cleanup:** Automatically tears down test rows (`contract_id = 8801`, `user_id IN (9001, 9002)`).

### 3. One-Click Batch Scripts
- **`run.bat`**: Launches the interactive CLI (`main.java`) with the MySQL connector in one double-click.
- **`test.bat`**: Executes `TestSystem.java` to verify all modules and database connections.


