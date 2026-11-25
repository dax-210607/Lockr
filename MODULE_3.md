# MODULE 3: Escrow Engine & Transaction Management

Module 3 implements the core business logic engine for **LOCKR** inside `service.EscrowEngine`. It handles contract funding, milestone payouts with platform fee mathematics, dispute handling, and guarantees ACID transactional integrity using JDBC `setAutoCommit(false)`, `commit()`, and `rollback()`.

---

## Scope: `service.EscrowEngine`

### 1. What It Does
`EscrowEngine` is the transactional orchestrator of the LOCKR escrow platform. It ensures that money never vanishes or duplicates during state changes. Whenever funds move between buyers, locked escrow reserves, sellers, and platform fees, all changes happen atomically within a single database transaction. If any error occurs (e.g. database timeout, constraint violation, or arithmetic issue), the entire operation rolls back to its exact prior state.

---

### 2. Overall Code Explanation

#### Imports Made & Purpose
- `import EXCEPTIONS.InsufficientFundsException;`  
  **Purpose:** Thrown when a buyer lacks funds to fund a contract or when locked funds are insufficient to release a milestone.
- `import MODEL.ContractStatus;`  
  **Purpose:** Enum used to validate and advance contract states (`CREATED` -> `FUNDED` -> `COMPLETED` / `DISPUTED`).
- `import MODEL.EscrowContract;`  
  **Purpose:** Represents the target contract being funded, released, or disputed.
- `import MODEL.Milestone;`  
  **Purpose:** Represents individual milestones being evaluated and marked as released.
- `import MODEL.user;`  
  **Purpose:** Represents the buyer and seller accounts receiving deposits and withdrawals.
- `import db.ContractDAO;`  
  **Purpose:** Executes database queries and updates for contracts and milestones within the shared transaction.
- `import db.DBconnection;`  
  **Purpose:** Factory to obtain database connections for transaction management.
- `import db.LedgerDAO;`  
  **Purpose:** Records immutable financial audit trails within the same transaction.
- `import db.userDAO;`  
  **Purpose:** Executes balance debit and credit updates for users within the shared transaction.
- `import java.math.BigDecimal;` and `import java.math.RoundingMode;`  
  **Purpose:** Executes exact fee calculations rounded to 2 decimal places using `RoundingMode.HALF_UP`.
- `import java.sql.Connection;` and `import java.sql.SQLException;`  
  **Purpose:** Manages the low-level JDBC transaction boundaries (`setAutoCommit`, `commit`, `rollback`, `close`).

---

#### Variables, Constants & Fields Defined
- `public static final BigDecimal FEE_PERCENTAGE = new BigDecimal("0.02");`  
  **Purpose:** Platform fee rate of 2% (0.02) deducted from released milestone amounts.
- `private final userDAO userDAO;`  
  **Purpose:** Data access object for user balance operations.
- `private final ContractDAO contractDAO;`  
  **Purpose:** Data access object for contract and milestone operations.
- `private final LedgerDAO ledgerDAO;`  
  **Purpose:** Data access object for the SQL audit log ledger.

---

#### Constructors

1. **`public EscrowEngine()`**
   - **Purpose:** Default constructor initializing default DAOs (`new userDAO()`, `new ContractDAO()`, `new LedgerDAO()`).

2. **`public EscrowEngine(userDAO userDAO, ContractDAO contractDAO, LedgerDAO ledgerDAO)`**
   - **Purpose:** Dependency injection constructor allowing custom or mock DAOs for testing.

---

#### Functions & Core Business Methods

### 1. `calculateFee(BigDecimal amount)`
- **Purpose:** Calculates the 2% platform fee for any monetary amount.
- **Parameters:** `BigDecimal amount` (the milestone or funds to calculate fee for).
- **Return Type:** `BigDecimal`
- **Logic:**
  ```java
  if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
  return amount.multiply(FEE_PERCENTAGE).setScale(2, RoundingMode.HALF_UP);
  ```

---

### 2. `fundContract(int contractId)`
- **Purpose:** Locks required funds from the Buyer into the Escrow Contract.
- **Parameters:** `int contractId` (identifier of the contract).
- **Exceptions Thrown:**
  - `IllegalArgumentException`: If contract does not exist.
  - `IllegalStateException`: If contract status is not `CREATED`, or total contract value is zero, or buyer is missing.
  - `InsufficientFundsException`: If buyer's available balance is less than `contract.getTotalContractValue()`.
  - `SQLException`: If database error occurs.
- **Step-by-Step Transaction Flow:**
  1. Opens connection: `con = DBconnection.getConnection()`.
  2. Begins transaction: `con.setAutoCommit(false)`.
  3. Fetches contract using `contractDAO.findById(con, contractId)`.
  4. Validates `status == ContractStatus.CREATED` and `totalValue > 0`.
  5. Fetches buyer and verifies `buyer.getBalance() >= totalValue`.
  6. Debits buyer: `buyer.withdraw(totalValue)` and updates MySQL: `userDAO.updateBalance(con, buyer.getUserId(), buyer.getBalance())`.
  7. Updates contract: sets `lockedFunds = totalValue`, updates status to `FUNDED` in MySQL.
  8. Records transaction in audit ledger: `ledgerDAO.recordEntry(...)`.
  9. Commits transaction: `con.commit()`.
  10. **Rollback handling:** If any exception occurs, `con.rollback()` is invoked and the exception is propagated.

---

### 3. `releaseMilestone(int contractId, int milestoneId)`
- **Purpose:** Releases funds for an approved milestone to the seller with platform fee deduction.
- **Parameters:** `int contractId`, `int milestoneId`.
- **Exceptions Thrown:**
  - `IllegalArgumentException`: If contract or milestone is not found.
  - `IllegalStateException`: If contract is not `FUNDED`, or milestone has already been released.
  - `InsufficientFundsException`: If contract locked funds are less than milestone amount.
- **Fee Math & Step-by-Step Flow:**
  1. Opens connection and begins transaction (`con.setAutoCommit(false)`).
  2. Validates contract is `FUNDED` and milestone is unreleased.
  3. Computes Fee Math:
     $$\text{platformFee} = \text{milestoneAmount} \times 0.02 \quad (\text{rounded half-up})$$
     $$\text{sellerPayout} = \text{milestoneAmount} - \text{platformFee}$$
  4. Deducts `milestoneAmount` from contract's `lockedFunds` in MySQL.
  5. Marks milestone `released = true` in memory and in MySQL table `milestones`.
  6. Credits `sellerPayout` to seller's account balance and updates MySQL `users` table.
  7. Checks if all milestones are released (`contract.areAllMilestonesReleased()`). If true, updates contract status to `COMPLETED` in MySQL.
  8. Records detailed audit entry in `ledger` table including amount, platform fee, and seller net.
  9. Commits transaction: `con.commit()`.
  10. **Rollback handling:** Any error triggers `con.rollback()`.

---

### 4. `raiseDispute(int contractId, String reason)`
- **Purpose:** Freezes all payouts and marks the contract as `DISPUTED`.
- **Parameters:** `int contractId`, `String reason` (explanation of dispute).
- **Validation:** Ensures contract is currently in `FUNDED` status.
- **Logic:**
  1. Starts JDBC transaction (`setAutoCommit(false)`).
  2. Updates contract status to `DISPUTED` in MySQL.
  3. Logs dispute entry and reason in `ledger` table.
  4. Commits transaction: `con.commit()`.

---

### 5. `resolveDispute(int contractId, boolean refundBuyer)`
- **Purpose:** Resolves a disputed contract by distributing remaining locked funds and marking the contract `COMPLETED`.
- **Parameters:**
  - `int contractId`: Identifier of the disputed contract.
  - `boolean refundBuyer`: `true` to return funds to Buyer; `false` to award funds to Seller.
- **Validation:** Ensures contract is currently in `DISPUTED` status.
- **Resolution Branches:**
  - **Case A: Refund Buyer (`refundBuyer == true`):**
    - 100% of remaining locked funds are credited back to the buyer's balance.
    - Updated in MySQL `users` table.
    - Audit log entry created.
  - **Case B: Award Seller (`refundBuyer == false`):**
    - Platform fee (2%) is calculated on remaining locked funds.
    - Net payout is credited to the seller's balance.
    - Updated in MySQL `users` table.
    - Audit log entry created.
  - **Finalization:**
    - Contract `lockedFunds` set to `0.00`.
    - Contract status set to `COMPLETED`.
    - Database committed (`con.commit()`).
    - Handled with full rollback on exception.

