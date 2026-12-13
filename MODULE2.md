# MODULE 2: Escrow Contract & Milestone Data Architecture

Module 2 constructs the multi-party contract and milestone layer for the **LOCKR** escrow platform. It manages the lifecycle state machine of an escrow contract (`ContractStatus`), individual deliverable milestones (`Milestone`), the aggregate escrow contract structure (`EscrowContract`), the database access layer (`ContractDAO`), and the relational tables (`contracts` and `milestones`).

---

## Scope 1: `MODEL.ContractStatus`

### 1. What It Does
`ContractStatus` is an enumeration that defines the discrete state machine for an escrow contract. It prevents invalid lifecycle transitions (such as adding milestones after funding or releasing milestones when disputed).

### 2. Overall Code Explanation

#### Imports
- None.

#### Enumerated Values Defined
- `CREATED`: Initial contract state where milestones and deliverables are still being drafted and added. No funds have been locked yet.
- `FUNDED`: The buyer has deposited and locked the total contract amount into escrow. Work can now proceed and milestones can be released.
- `COMPLETED`: All milestones have been approved and released to the seller, or a dispute was finalized and remaining funds distributed.
- `DISPUTED`: A formal dispute has been raised by a party. Payouts are frozen until administrative or agreed resolution.

---

## Scope 2: `MODEL.Milestone`

### 1. What It Does
The `Milestone` class represents a specific sub-task or deliverable within an escrow contract. Each milestone has its own monetary value and release state (`released`). Once released, funds for that milestone are credited to the seller.

### 2. Overall Code Explanation

#### Imports
- `import java.math.BigDecimal;`  
  **Purpose:** Guarantees precise milestone value calculations without rounding errors.

#### Variables & Fields Defined
- `private final int milestoneId`:  
  **Purpose:** Unique identifier for this milestone within its parent contract.
- `private final String title`:  
  **Purpose:** Description or title of the deliverable (e.g., "UI Wireframes", "Backend JDBC Engine").
- `private final BigDecimal amount`:  
  **Purpose:** The amount in USD/currency allocated to this milestone.
- `private boolean released`:  
  **Purpose:** Boolean flag indicating whether the funds for this milestone have been disbursed to the seller. Default is `false`.

#### Constructors & Functions

1. **`public Milestone(int milestoneId, String title, BigDecimal amount)`**
   - **Purpose:** Initializes a milestone with its ID, title, and value.
   - **Validation:**
     - `title == null || title.isBlank()`: Throws `IllegalArgumentException("Milestone title cannot be empty.")`.
     - `amount == null || amount <= 0`: Throws `IllegalArgumentException("Milestone amount must be greater than zero.")`.
   - **Default State:** `this.released = false`.

2. **`public void markReleased()`**
   - **Purpose:** Marks the milestone as paid/released.
   - **Validation:** If `this.released` is already `true`, throws `IllegalStateException("Milestone '...' has already been released.")` to protect against duplicate payouts.
   - **Logic:** `this.released = true;`

3. **`public int getMilestoneId()`**
   - **Purpose:** Returns the milestone's integer identifier.

4. **`public String getTitle()`**
   - **Purpose:** Returns the title string.

5. **`public BigDecimal getAmount()`**
   - **Purpose:** Returns the milestone amount.

6. **`public boolean isReleased()`**
   - **Purpose:** Returns whether the milestone has already been released (`true`/`false`).

7. **`public void setReleased(boolean released)`**
   - **Purpose:** Setter used by DAO when hydrating milestone state from database.

8. **`public String toString()`**
   - **Purpose:** Returns a readable string representation of the milestone.

---

## Scope 3: `MODEL.EscrowContract`

### 1. What It Does
`EscrowContract` is the aggregate root entity representing a complete escrow agreement between a Buyer and a Seller. It tracks contract status, locked funds held in escrow, and the collection of deliverable `Milestone`s.

### 2. Overall Code Explanation

#### Imports
- `import java.math.BigDecimal;` — Precision decimal representation for locked funds and total contract amounts.
- `import java.util.ArrayList;` and `import java.util.List;` — Dynamic collection to hold multiple milestone deliverables.

#### Variables & Fields Defined
- `private final int contractId`: Unique integer contract identifier.
- `private final user buyer`: The purchasing party paying the funds.
- `private final user seller`: The service provider receiving funds upon milestone completion.
- `private final List<Milestone> milestones`: Collection of milestones associated with this contract.
- `private ContractStatus status`: Current state of the contract (`CREATED`, `FUNDED`, `COMPLETED`, `DISPUTED`).
- `private BigDecimal lockedFunds`: The amount currently locked in escrow.

#### Constructors & Functions

1. **`public EscrowContract(int contractId, user buyer, user seller)`**
   - **Purpose:** Initializes a contract between buyer and seller.
   - **Validation:**
     - Ensures neither `buyer` nor `seller` is null.
     - Ensures `buyer.getUserId() != seller.getUserId()`.
   - **Defaults:** `milestones = new ArrayList<>()`, `status = ContractStatus.CREATED`, `lockedFunds = BigDecimal.ZERO`.

2. **`public void addMilestone(Milestone milestone)`**
   - **Purpose:** Adds a new milestone to the contract.
   - **Validation:** Checks `if (this.status != ContractStatus.CREATED)`. Milestones cannot be added after a contract has been funded.

3. **`public BigDecimal getTotalContractValue()`**
   - **Purpose:** Sums the amounts of all milestones defined in the contract to determine the total escrow value required for funding.
   - **Logic:** Iterates over `milestones` and accumulates `total.add(m.getAmount())`.

4. **`public boolean areAllMilestonesReleased()`**
   - **Purpose:** Checks if every milestone in the contract has been released.
   - **Logic:** Returns `false` if `milestones.isEmpty()`; returns `false` if any `!m.isReleased()`; returns `true` if all are released.

5. **`public Milestone getMilestoneById(int milestoneId)`**
   - **Purpose:** Searches the milestones list by milestone ID and returns the matching `Milestone` (or `null` if not found).

6. **Getters & Setters:**
   - `getContractId()`, `getBuyer()`, `getSeller()`, `getMilestones()`, `getStatus()`, `getLockedFunds()`
   - `setStatus(ContractStatus status)`
   - `setLockedFunds(BigDecimal lockedFunds)`

7. **`public String toString()`**
   - **Purpose:** Returns formatted debug/display summary of the contract.

---

## Scope 4: `db.ContractDAO`

### 1. What It Does
`ContractDAO` handles all persistence operations for `contracts` and `milestones` in MySQL. It reconstructs full `EscrowContract` domain graphs (including linked buyer, seller, and ordered milestones) and supports transactional execution via connection passing.

### 2. Overall Code Explanation

#### Imports
- `import MODEL.ContractStatus;` — Enum mapping.
- `import MODEL.EscrowContract;` — Domain entity.
- `import MODEL.Milestone;` — Child entities.
- `import MODEL.user;` — Linked parties.
- `import java.math.BigDecimal;` — Currency precision.
- `import java.sql.*;` — JDBC query interfaces.
- `import java.util.*;` — Collections.

#### Variables & Fields Defined
- `private final userDAO userDAO = new userDAO();`  
  **Purpose:** Reuses `userDAO` to fetch Buyer and Seller user entities by ID when hydrating contract records.

#### Functions

1. **`createContract(EscrowContract contract)` & `createContract(Connection con, EscrowContract contract)`**
   - **Purpose:** Inserts the contract row into `contracts` table and automatically iterates through all defined milestones to insert them into the `milestones` table.
   - **SQL (Contracts):** `INSERT INTO contracts (contract_id, buyer_id, seller_id, status, locked_funds) VALUES (?, ?, ?, ?, ?)`

2. **`addMilestone(int contractId, Milestone milestone)` & `addMilestone(Connection con, int contractId, Milestone milestone)`**
   - **Purpose:** Inserts a milestone record tied to the given contract ID.
   - **SQL:** `INSERT INTO milestones (milestone_id, contract_id, title, amount, released) VALUES (?, ?, ?, ?, ?)`

3. **`findById(int contractId)` & `findById(Connection con, int contractId)`**
   - **Purpose:** Reads contract by ID, fetches buyer and seller via `userDAO`, fetches all child milestones ordered by `milestone_id`, constructs `EscrowContract`, attaches milestones, and sets status and locked funds.
   - **SQL:** 
     - `SELECT contract_id, buyer_id, seller_id, status, locked_funds FROM contracts WHERE contract_id = ?`
     - `SELECT milestone_id, title, amount, released FROM milestones WHERE contract_id = ? ORDER BY milestone_id ASC`

4. **`updateStatus(int contractId, ContractStatus status)` & `updateStatus(Connection con, int contractId, ContractStatus status)`**
   - **Purpose:** Updates contract status column in MySQL.
   - **SQL:** `UPDATE contracts SET status = ? WHERE contract_id = ?`

5. **`updateLockedFunds(int contractId, BigDecimal lockedFunds)` & `updateLockedFunds(Connection con, int contractId, BigDecimal lockedFunds)`**
   - **Purpose:** Updates locked funds column in MySQL.
   - **SQL:** `UPDATE contracts SET locked_funds = ? WHERE contract_id = ?`

6. **`updateMilestoneStatus(int contractId, int milestoneId, boolean released)` & `updateMilestoneStatus(Connection con, int contractId, int milestoneId, boolean released)`**
   - **Purpose:** Updates the `released` boolean flag for a specific milestone under a contract.
   - **SQL:** `UPDATE milestones SET released = ? WHERE contract_id = ? AND milestone_id = ?`

7. **`getAllContracts()` & `getAllContracts(Connection con)`**
   - **Purpose:** Queries all contract IDs and returns a `List<EscrowContract>` for reporting and CLI listing.

---

## Scope 5: MySQL `contracts` and `milestones` Tables

### 1. What They Do
These tables store the escrow contracts and their individual deliverable milestones with foreign key relational integrity referencing the `users` table.

### 2. SQL DDL Definitions

```sql
-- Contracts Table
CREATE TABLE IF NOT EXISTS contracts (
    contract_id INT PRIMARY KEY,
    buyer_id INT NOT NULL,
    seller_id INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    locked_funds DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE RESTRICT,
    FOREIGN KEY (seller_id) REFERENCES users(user_id) ON DELETE RESTRICT
);

-- Milestones Table
CREATE TABLE IF NOT EXISTS milestones (
    milestone_id INT NOT NULL,
    contract_id INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    released BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (contract_id, milestone_id),
    FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE CASCADE
);
```

### 3. Column Details & Constraints
- **`contracts.contract_id`**: Primary Key identifying the contract.
- **`contracts.buyer_id` / `contracts.seller_id`**: Foreign keys referencing `users(user_id)`.
- **`contracts.status`**: Stores status as string (`CREATED`, `FUNDED`, `COMPLETED`, `DISPUTED`).
- **`contracts.locked_funds`**: Escrow funds locked in `DECIMAL(15, 2)`.
- **`milestones.milestone_id` & `contract_id`**: Composite Primary Key `(contract_id, milestone_id)` allowing milestone numbering starting at 1 per contract.
- **`milestones.released`**: `BOOLEAN` indicating whether payout has been disbursed.
- **`ON DELETE CASCADE`**: Deleting a contract automatically cleans up its associated milestones.

