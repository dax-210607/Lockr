# PLAN — Feature 4: Partial Dispute Split

## 1. Objective
Upgrade `EscrowEngine.resolveDispute()` from an all-or-nothing decision (100% Buyer refund or 100% Seller payout) to support **custom percentage splits** (e.g., 60% to Seller, 40% refunded to Buyer).

This models real-world escrow arbitration where partial work was completed before a dispute occurred:
- The Seller receives their awarded percentage **minus the 2% platform fee** (which goes to `platform_treasury`).
- The Buyer receives a full refund of the remaining percentage (no fee charged on refunded funds).
- Everything executes atomically inside a single JDBC transaction.

---

## 2. File-by-File Implementation Plan

### A. Database Layer
- **No schema changes required.** Uses existing `users`, `contracts`, `ledger`, and `platform_treasury` tables.

---

### B. Service Layer (`src/service/EscrowEngine.java`)
1. **Keep Existing Method for Backward Compatibility**:
   - `public void resolveDispute(int contractId, boolean refundBuyer) throws SQLException`
   - Delegate to `resolveDisputeSplit(contractId, refundBuyer ? 0 : 100)`.
2. **New Method**:
   - `public void resolveDisputeSplit(int contractId, int sellerPercentage) throws SQLException`
3. **Validation**:
   - Check `sellerPercentage >= 0 && sellerPercentage <= 100`. Throw `IllegalArgumentException` otherwise.
   - Fetch contract via `contractDAO.findById(con, contractId)`. Throw `IllegalArgumentException` if `null`.
   - Verify `contract.getStatus() == ContractStatus.DISPUTED`. Throw `IllegalStateException` otherwise.
4. **Split Math (`BigDecimal` with `RoundingMode.HALF_UP`)**:
   - `BigDecimal remainingFunds = contract.getLockedFunds();`
   - `BigDecimal sellerShare = remainingFunds.multiply(BigDecimal.valueOf(sellerPercentage)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);`
   - `BigDecimal buyerRefund = remainingFunds.subtract(sellerShare);`
   - **If `sellerShare.compareTo(BigDecimal.ZERO) > 0`**:
     - `BigDecimal platformFee = calculateFee(sellerShare);`
     - `BigDecimal sellerNet = sellerShare.subtract(platformFee);`
     - Credit `sellerNet` to Seller (`seller.deposit(sellerNet)` + `userDAO.updateBalance(...)`).
     - Credit `platformFee` to `treasuryDAO.addRevenue(con, platformFee)`.
   - **If `buyerRefund.compareTo(BigDecimal.ZERO) > 0`**:
     - Credit `buyerRefund` to Buyer (`buyer.deposit(buyerRefund)` + `userDAO.updateBalance(...)`).
   - **Finalize Contract**:
     - Set `contract.setLockedFunds(BigDecimal.ZERO)` and `contract.setStatus(ContractStatus.COMPLETED)`.
     - Persist via `contractDAO.updateLockedFunds(...)` and `contractDAO.updateStatus(...)`.
   - **Audit Log**:
     - Record `RESOLVE_DISPUTE` in `ledger` with `remainingFunds`, `platformFee`, and a description detailing the split percentages, Seller net, Buyer refund, and fee.
   - Commit via `con.commit()` (or `con.rollback()` on any exception).

---

### C. Presentation Layer (`src/main.java`)
1. **Update `handleResolveDispute()`**:
   - Present 3 resolution choices:
     1. Refund 100% remaining funds to Buyer
     2. Release 100% remaining funds to Seller (minus 2% fee)
     3. **Custom Percentage Split** (e.g., 60% Seller / 40% Buyer)
   - If Option 3 is chosen:
     - Prompt `Enter percentage to award Seller (0-100): ` using `readIntInput()`.
     - Validate `0 <= sellerPct <= 100`.
     - Call `escrowEngine.resolveDisputeSplit(contractId, sellerPct)`.
     - Print confirmation showing the split percentages.

---

## 3. Verification Plan
- Compile all Java files with `javac`.
- Create, fund, and raise a dispute on a test contract (e.g., `$1000.00` locked).
- Resolve with a **60% Seller / 40% Buyer** split:
  - Seller share = `$600.00` $\rightarrow$ 2% fee = `$12.00` $\rightarrow$ Seller receives `$588.00`.
  - Buyer refund = `$400.00`.
  - `platform_treasury` increases by `$12.00`.
  - Contract status becomes `COMPLETED` with `locked_funds = 0.00`.
