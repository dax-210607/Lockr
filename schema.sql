-- ========================================================
-- LOCKR Database Schema
-- Run this in MySQL to initialize all tables
-- ========================================================

CREATE DATABASE IF NOT EXISTS LOCKR;
USE LOCKR;

-- 1. Users Table (Module 1)
CREATE TABLE IF NOT EXISTS users (
    user_id INT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00
);

-- 2. Escrow Contracts Table (Module 2)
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

-- 3. Milestones Table (Module 2)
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

-- 4. Audit Ledger Log Table (Module 4)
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

-- 5. Platform Treasury Table (Platform Revenue)
CREATE TABLE IF NOT EXISTS platform_treasury (
    treasury_id INT PRIMARY KEY,
    total_revenue DECIMAL(15, 2) NOT NULL DEFAULT 0.00
);
INSERT IGNORE INTO platform_treasury (treasury_id, total_revenue) VALUES (1, 0.00);

