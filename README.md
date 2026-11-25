# LOCKR — Milestone-Based Escrow System

**LOCKR** is a decentralized-style milestone escrow application built in Java with JDBC and MySQL. It ensures secure peer-to-peer financial transactions by locking buyer funds in an escrow vault and releasing payouts incrementally to sellers as project milestones are verified and approved.

---

## Key Features

- **ACID Transaction Management:** Uses JDBC manual transaction handling (`setAutoCommit(false)`, `commit()`, and `rollback()`) to ensure money is never duplicated or lost.
- **Platform Fee Mathematics:** Automatically calculates and deducts platform fees (default 2%) upon milestone releases.
- **Dispute Resolution Mechanism:** Allows locking/freezing funds under `DISPUTED` status, with admin/arbitration resolution to either refund the buyer or award the seller.
- **Immutable Audit Ledger:** Every state change, funding, payout, and fee is logged to an audit trail with exact timestamps.
- **Interactive Console CLI:** User-friendly command-line interface driven by `Scanner` with input validation and clear formatted displays.

---

## Module Documentation

Detailed line-by-line documentation for each module is available in their respective markdown files:

| Module | Documentation File | Description |
| :--- | :--- | :--- |
| **Module 1** | [MODULE_1.md](MODULE_1.md) | `user`, `InsufficientFundsException`, `DBconnection`, `userDAO`, and MySQL `users` table |
| **Module 2** | [MODULE_2.md](MODULE_2.md) | `ContractStatus`, `Milestone`, `EscrowContract`, `ContractDAO`, and `contracts`/`milestones` tables |
| **Module 3** | [MODULE_3.md](MODULE_3.md) | `EscrowEngine` (funding, milestone payouts, 2% fee math, disputes, and JDBC commit/rollback) |
| **Module 4** | [MODULE_4.md](MODULE_4.md) | `LedgerEntry`, `LedgerDAO` (audit log), and the interactive Console CLI in `main.java` |

---

## Database Setup

1. Open your MySQL client (MySQL Workbench, MySQL Shell, or command line).
2. Run the commands in [schema.sql](schema.sql):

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

## Build & Run Instructions

Ensure you have Java 17+ and the MySQL Connector JAR (included under `lib/mysql-connector-j-26.10.0.jar`).

### 1. Compile
```powershell
$javaFiles = (Get-ChildItem -Path src -Recurse -Filter *.java).FullName
javac -cp ".;lib/mysql-connector-j-26.10.0.jar" -d out/production/LOCKR $javaFiles
```

### 2. Run
```powershell
java -cp "out/production/LOCKR;lib/mysql-connector-j-26.10.0.jar" main
```

---

## Project Structure

```text
LOCKR/
├── lib/
│   └── mysql-connector-j-26.10.0.jar   # MySQL JDBC Driver
├── src/
│   ├── main.java                       # Interactive Console CLI
│   ├── MODEL/
│   │   ├── ContractStatus.java         # Enum: CREATED, FUNDED, COMPLETED, DISPUTED
│   │   ├── EscrowContract.java         # Escrow Contract Aggregate
│   │   ├── LedgerEntry.java            # Immutable Audit Record
│   │   ├── Milestone.java              # Deliverable Milestone Entity
│   │   └── user.java                   # User Account Model
│   ├── EXCEPTIONS/
│   │   └── InsufficientFundsException.java # Financial shortfalls
│   ├── db/
│   │   ├── DBconnection.java           # JDBC Connection Factory
│   │   ├── userDAO.java                # User persistence layer
│   │   ├── ContractDAO.java            # Contract & Milestone persistence
│   │   └── LedgerDAO.java              # Audit trail persistence
│   └── service/
│       └── EscrowEngine.java           # ACID Escrow Transaction Engine
├── MODULE_1.md                         # Detailed Module 1 Code Breakdown
├── MODULE_2.md                         # Detailed Module 2 Code Breakdown
├── MODULE_3.md                         # Detailed Module 3 Code Breakdown
├── MODULE_4.md                         # Detailed Module 4 Code Breakdown
├── schema.sql                          # MySQL Database DDL
└── README.md                           # System Overview & Quickstart
```

