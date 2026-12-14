# FEATURE 4: Partial Dispute Split

This feature upgrades `EscrowEngine.resolveDispute()` from an all-or-nothing choice (100% Buyer or 100% Seller) to support **custom percentage splits** (e.g., 60% to Seller, 40% refunded to Buyer) inside a single atomic JDBC transaction.

---

## 1. What It Does
- Allows an arbitrator/user resolving a `DISPUTED` contract to choose a **custom percentage split** (`0–100%` to Seller, remainder to Buyer).
- Calculates the Seller's share, deducts the **2% platform fee** on the Seller's portion, credits the net payout to the Seller, and adds the fee to `platform_treasury`.
- Refunds the Buyer's share in full (0% fee on refunds).
- Zeroes `locked_funds`, marks the contract `COMPLETED`, and logs the split breakdown in `ledger`.

---

## 2. Changes Made Across the Codebase

| Layer | File | Change Summary |
| :--- | :--- | :--- |
| **Service** | `src/service/EscrowEngine.java` | Added `resolveDisputeSplit(int contractId, int sellerPercentage)` and delegated `resolveDispute(int, boolean)` to it. |
| **CLI** | `src/main.java` | Updated `handleResolveDispute()` with **Option 3: Custom Percentage Split**. |

---

## 3. Detailed Code Breakdown

### A. `service.EscrowEngine` (`src/service/EscrowEngine.java`)
- **`public void resolveDispute(int contractId, boolean refundBuyer)`**:
  - Preserved for backward compatibility; delegates to `resolveDisputeSplit(contractId, refundBuyer ? 0 : 100)`.
- **`public void resolveDisputeSplit(int contractId, int sellerPercentage)`**:
  - Validates `0 <= sellerPercentage <= 100` and `contract.getStatus() == ContractStatus.DISPUTED`.
  - Computes `sellerShare = remainingFunds * sellerPercentage / 100` (`RoundingMode.HALF_UP`) and `buyerRefund = remainingFunds - sellerShare`.
  - Credits `sellerNet` (`sellerShare - platformFee`) to Seller and `platformFee` to `treasuryDAO` when `sellerShare > 0`.
  - Credits `buyerRefund` to Buyer when `buyerRefund > 0`.
  - Sets `locked_funds = 0.00`, `status = COMPLETED`, records `RESOLVE_DISPUTE` in `ledger`, and commits (or rolls back on error).

### B. `main.java` (`src/main.java`)
- **`handleResolveDispute()`**: Added choice `3. Custom Percentage Split (e.g., 60% Seller / 40% Buyer)`, prompts for `sellerPct`, validates `0–100`, and calls `escrowEngine.resolveDisputeSplit(contractId, sellerPct)`.

---

## 4. Java Features Used & Their Theory

1. **Precision `BigDecimal` Division (`divide(..., 2, RoundingMode.HALF_UP)`)**
   - *Theory:* Percentage splits can produce repeating decimals; `setScale`/2-decimal `HALF_UP` rounding ensures exact cent-level accounting, and `remainingFunds.subtract(sellerShare)` guarantees `sellerShare + buyerRefund == remainingFunds` with zero rounding drift.
2. **Method Delegation**
   - *Theory:* Having `resolveDispute(int, boolean)` delegate to `resolveDisputeSplit(int, int)` eliminates duplicated JDBC transaction boilerplate while keeping existing callers working.
