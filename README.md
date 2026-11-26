# LOCKR — Milestone-Based Escrow System

**LOCKR** is a decentralized-style milestone escrow application built in Java with JDBC and MySQL. It ensures secure peer-to-peer financial transactions by locking buyer funds in an escrow vault and releasing payouts incrementally to sellers as project deliverables are verified and approved.

---

## Key Features

- **ACID Transaction Management:** Uses JDBC manual transaction handling (`setAutoCommit(false)`, `commit()`, and `rollback()`) to ensure money is never duplicated or lost.
- **Platform Fee Mathematics:** Automatically calculates and deducts platform fees (default 2%) upon milestone releases.
- **Dispute Resolution Mechanism:** Allows locking/freezing funds under `DISPUTED` status, with resolution options to either refund the buyer or award the seller.
- **Immutable Audit Ledger:** Every state change, funding, payout, and fee is logged to an audit trail with exact timestamps.
- **Interactive Console CLI:** User-friendly command-line interface driven by `Scanner` with non-crashing input validation and clear formatted tables.
- **Zero-Config Portability:** Auto-bootstraps database `LOCKR` and all 4 tables on first launch via `DatabaseInitializer`, with plain-text credentials configurable in `db.properties`.

---

## Module Documentation

Detailed line-by-line documentation for each module is available in their respective markdown files:

| Module | Documentation File | Description |
| :--- | :--- | :--- |
| **Module 1** | [MODULE_1.md](MODULE_1.md) | `user`, `InsufficientFundsException`, `DBconnection`, `userDAO`, `DatabaseInitializer`, `db.properties`, and MySQL `users` table |
| **Module 2** | [MODULE_2.md](MODULE_2.md) | `ContractStatus`, `Milestone`, `EscrowContract`, `ContractDAO`, and `contracts`/`milestones` tables |
| **Module 3** | [MODULE_3.md](MODULE_3.md) | `EscrowEngine` (funding, milestone payouts, 2% fee math, disputes, and JDBC commit/rollback) |
| **Module 4** | [MODULE_4.md](MODULE_4.md) | `LedgerEntry`, `LedgerDAO` (audit log), interactive Console CLI in `main.java`, `TestSystem.java`, and launch scripts |

---

## Database Configuration & Setup

### Automatic Setup (Default)
When you start the application (`main.java`), `DatabaseInitializer` automatically connects to your MySQL server and creates the `LOCKR` database and all 4 required tables if they do not exist yet.

### Changing Database Credentials
To change your MySQL username or password, simply edit [`db.properties`](db.properties) in the root folder:
```properties
db.url=jdbc:mysql://localhost:3306/LOCKR
db.user=root
db.password=your_password_here
```

### Manual Setup (Optional)
If you prefer to create the tables manually, run [`schema.sql`](schema.sql) in MySQL Workbench or CLI:
```sql
CREATE DATABASE IF NOT EXISTS LOCKR;
USE LOCKR;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    user_id INT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00
);

-- 2. Escrow Contracts Table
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

-- 3. Milestones Table
CREATE TABLE IF NOT EXISTS milestones (
    milestone_id INT NOT NULL,
    contract_id INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    released BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (contract_id, milestone_id),
    FOREIGN KEY (contract_id) REFERENCES contracts(contract_id) ON DELETE CASCADE
);

-- 4. Audit Ledger Table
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

---

## Quick Launch & Execution

### Option A: One-Click (Windows)
- Double-click **`run.bat`** to launch the interactive console CLI.
- Double-click **`test.bat`** to run the full automated verification test suite.

### Option B: Command Line

#### 1. Compile All Sources
```powershell
$javaFiles = (Get-ChildItem -Path src -Recurse -Filter *.java).FullName
javac -cp ".;lib/mysql-connector-j-26.10.0.jar" -d out/production/LOCKR $javaFiles
```

#### 2. Run Interactive CLI
```powershell
java -cp "out/production/LOCKR;lib/mysql-connector-j-26.10.0.jar" main
```

#### 3. Run Automated Tests
```powershell
java -cp "out/production/LOCKR;lib/mysql-connector-j-26.10.0.jar" TestSystem
```

---

## Project Structure

```text
LOCKR/
├── lib/
│   └── mysql-connector-j-26.10.0.jar   # MySQL JDBC Driver
├── src/
│   ├── main.java                       # Interactive Console CLI
│   ├── TestSystem.java                 # Automated System Verification Suite
│   ├── MODEL/
│   │   ├── ContractStatus.java         # Enum: CREATED, FUNDED, COMPLETED, DISPUTED
│   │   ├── EscrowContract.java         # Escrow Contract Aggregate Root
│   │   ├── LedgerEntry.java            # Immutable Audit Record Entity
│   │   ├── Milestone.java              # Deliverable Milestone Entity
│   │   └── user.java                   # User Account Model with Balance Checks
│   ├── EXCEPTIONS/
│   │   └── InsufficientFundsException.java # Runtime Overdraft Exception
│   ├── db/
│   │   ├── DBconnection.java           # Central JDBC Factory & Properties Loader
│   │   ├── DatabaseInitializer.java    # Automated Database & Tables Setup
│   │   ├── userDAO.java                # User CRUD & Balance Operations
│   │   ├── ContractDAO.java            # Contract & Milestone Persistence
│   │   └── LedgerDAO.java              # Audit Trail Persistence
│   └── service/
│       └── EscrowEngine.java           # ACID Escrow Transaction Engine
├── MODULE_1.md                         # Detailed Module 1 Code Breakdown
├── MODULE_2.md                         # Detailed Module 2 Code Breakdown
├── MODULE_3.md                         # Detailed Module 3 Code Breakdown
├── MODULE_4.md                         # Detailed Module 4 Code Breakdown
├── schema.sql                          # MySQL Database DDL Script
├── db.properties                       # External Database Credentials
├── run.bat                             # One-Click CLI Launcher
├── test.bat                            # One-Click Test Runner
└── README.md                           # System Overview & Architecture
```
