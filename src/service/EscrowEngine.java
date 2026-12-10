package service;

import EXCEPTIONS.InsufficientFundsException;
import MODEL.ContractStatus;
import MODEL.EscrowContract;
import MODEL.Milestone;
import MODEL.user;
import db.ContractDAO;
import db.DBconnection;
import db.LedgerDAO;
import db.TreasuryDAO;
import db.userDAO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;

public class EscrowEngine {

    public static final BigDecimal FEE_PERCENTAGE = new BigDecimal("0.02"); // 2% platform fee

    private final userDAO userDAO;
    private final ContractDAO contractDAO;
    private final LedgerDAO ledgerDAO;
    private final TreasuryDAO treasuryDAO;

    public EscrowEngine() {
        this.userDAO = new userDAO();
        this.contractDAO = new ContractDAO();
        this.ledgerDAO = new LedgerDAO();
        this.treasuryDAO = new TreasuryDAO();
    }

    public EscrowEngine(userDAO userDAO, ContractDAO contractDAO, LedgerDAO ledgerDAO) {
        this.userDAO = userDAO;
        this.contractDAO = contractDAO;
        this.ledgerDAO = ledgerDAO;
        this.treasuryDAO = new TreasuryDAO();
    }

    public BigDecimal calculateFee(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return amount.multiply(FEE_PERCENTAGE).setScale(2, RoundingMode.HALF_UP);
    }

    public void fundContract(int contractId) throws SQLException {
        Connection con = null;
        try {
            con = DBconnection.getConnection();
            con.setAutoCommit(false);

            EscrowContract contract = contractDAO.findById(con, contractId);
            if (contract == null) {
                throw new IllegalArgumentException("Contract #" + contractId + " not found.");
            }
            if (contract.getStatus() != ContractStatus.CREATED) {
                throw new IllegalStateException("Only CREATED contracts can be funded. Current status: " + contract.getStatus());
            }

            BigDecimal totalValue = contract.getTotalContractValue();
            if (totalValue.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("Contract has no milestones or 0.00 total value. Add milestones first.");
            }

            user buyer = userDAO.findById(con, contract.getBuyer().getUserId());
            if (buyer == null) {
                throw new IllegalStateException("Buyer not found for contract #" + contractId);
            }

            if (buyer.getBalance().compareTo(totalValue) < 0) {
                throw new InsufficientFundsException("Buyer " + buyer.getName() + " has insufficient balance (" +
                        buyer.getBalance() + ") to fund contract requiring " + totalValue);
            }

            // Deduct funds from buyer
            buyer.withdraw(totalValue);
            userDAO.updateBalance(con, buyer.getUserId(), buyer.getBalance());

            // Update contract locked funds & status
            contract.setLockedFunds(totalValue);
            contract.setStatus(ContractStatus.FUNDED);
            contractDAO.updateLockedFunds(con, contractId, totalValue);
            contractDAO.updateStatus(con, contractId, ContractStatus.FUNDED);

            // Audit log
            ledgerDAO.recordEntry(con, contractId, buyer.getUserId(), "FUND_CONTRACT", totalValue, BigDecimal.ZERO,
                    "Buyer funded contract #" + contractId + " with " + totalValue);

            con.commit();
        } catch (Exception ex) {
            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            } else if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            } else {
                throw new RuntimeException("Unexpected error during contract funding: " + ex.getMessage(), ex);
            }
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }

    public void releaseMilestone(int contractId, int milestoneId) throws SQLException {
        Connection con = null;
        try {
            con = DBconnection.getConnection();
            con.setAutoCommit(false);

            EscrowContract contract = contractDAO.findById(con, contractId);
            if (contract == null) {
                throw new IllegalArgumentException("Contract #" + contractId + " not found.");
            }
            if (contract.getStatus() != ContractStatus.FUNDED) {
                throw new IllegalStateException("Milestones can only be released on FUNDED contracts. Current status: " + contract.getStatus());
            }

            Milestone milestone = contract.getMilestoneById(milestoneId);
            if (milestone == null) {
                throw new IllegalArgumentException("Milestone #" + milestoneId + " not found in contract #" + contractId);
            }
            if (milestone.isReleased()) {
                throw new IllegalStateException("Milestone #" + milestoneId + " is already released.");
            }

            BigDecimal milestoneAmount = milestone.getAmount();
            if (contract.getLockedFunds().compareTo(milestoneAmount) < 0) {
                throw new InsufficientFundsException("Contract locked funds (" + contract.getLockedFunds() +
                        ") are less than milestone amount (" + milestoneAmount + ")");
            }

            // Fee Math
            BigDecimal platformFee = calculateFee(milestoneAmount);
            BigDecimal sellerPayout = milestoneAmount.subtract(platformFee);

            // Deduct from contract locked funds
            BigDecimal updatedLockedFunds = contract.getLockedFunds().subtract(milestoneAmount);
            contract.setLockedFunds(updatedLockedFunds);
            contractDAO.updateLockedFunds(con, contractId, updatedLockedFunds);

            // Mark milestone released
            milestone.markReleased();
            contractDAO.updateMilestoneStatus(con, contractId, milestoneId, true);

            // Credit payout to seller
            user seller = userDAO.findById(con, contract.getSeller().getUserId());
            seller.deposit(sellerPayout);
            userDAO.updateBalance(con, seller.getUserId(), seller.getBalance());

            // Credit platform fee to treasury
            treasuryDAO.addRevenue(con, platformFee);

            // Check if all milestones are now released -> contract COMPLETED
            if (contract.areAllMilestonesReleased()) {
                contract.setStatus(ContractStatus.COMPLETED);
                contractDAO.updateStatus(con, contractId, ContractStatus.COMPLETED);
            }

            // Audit log
            ledgerDAO.recordEntry(con, contractId, seller.getUserId(), "RELEASE_MILESTONE", milestoneAmount, platformFee,
                    "Milestone #" + milestoneId + " ('" + milestone.getTitle() + "') released. Payout: " +
                            sellerPayout + ", Platform Fee (2%): " + platformFee);

            con.commit();
        } catch (Exception ex) {
            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            } else if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            } else {
                throw new RuntimeException("Unexpected error during milestone payout: " + ex.getMessage(), ex);
            }
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }

    public void raiseDispute(int contractId, String reason) throws SQLException {
        Connection con = null;
        try {
            con = DBconnection.getConnection();
            con.setAutoCommit(false);

            EscrowContract contract = contractDAO.findById(con, contractId);
            if (contract == null) {
                throw new IllegalArgumentException("Contract #" + contractId + " not found.");
            }
            if (contract.getStatus() != ContractStatus.FUNDED) {
                throw new IllegalStateException("Disputes can only be raised on FUNDED contracts. Current status: " + contract.getStatus());
            }

            contract.setStatus(ContractStatus.DISPUTED);
            contractDAO.updateStatus(con, contractId, ContractStatus.DISPUTED);

            ledgerDAO.recordEntry(con, contractId, contract.getBuyer().getUserId(), "RAISE_DISPUTE",
                    contract.getLockedFunds(), BigDecimal.ZERO, "Dispute raised: " + reason);

            con.commit();
        } catch (Exception ex) {
            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            } else if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            } else {
                throw new RuntimeException("Unexpected error during raising dispute: " + ex.getMessage(), ex);
            }
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }

    public void resolveDispute(int contractId, boolean refundBuyer) throws SQLException {
        resolveDisputeSplit(contractId, refundBuyer ? 0 : 100);
    }

    public void resolveDisputeSplit(int contractId, int sellerPercentage) throws SQLException {
        if (sellerPercentage < 0 || sellerPercentage > 100) {
            throw new IllegalArgumentException("Seller percentage must be between 0 and 100.");
        }

        Connection con = null;
        try {
            con = DBconnection.getConnection();
            con.setAutoCommit(false);

            EscrowContract contract = contractDAO.findById(con, contractId);
            if (contract == null) {
                throw new IllegalArgumentException("Contract #" + contractId + " not found.");
            }
            if (contract.getStatus() != ContractStatus.DISPUTED) {
                throw new IllegalStateException("Only DISPUTED contracts can be resolved. Current status: " + contract.getStatus());
            }

            BigDecimal remainingFunds = contract.getLockedFunds();
            BigDecimal sellerShare = remainingFunds
                    .multiply(BigDecimal.valueOf(sellerPercentage))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            BigDecimal buyerRefund = remainingFunds.subtract(sellerShare);

            BigDecimal platformFee = BigDecimal.ZERO;
            BigDecimal sellerNet = BigDecimal.ZERO;

            if (sellerShare.compareTo(BigDecimal.ZERO) > 0) {
                platformFee = calculateFee(sellerShare);
                sellerNet = sellerShare.subtract(platformFee);

                user seller = userDAO.findById(con, contract.getSeller().getUserId());
                seller.deposit(sellerNet);
                userDAO.updateBalance(con, seller.getUserId(), seller.getBalance());

                treasuryDAO.addRevenue(con, platformFee);
            }

            if (buyerRefund.compareTo(BigDecimal.ZERO) > 0) {
                user buyer = userDAO.findById(con, contract.getBuyer().getUserId());
                buyer.deposit(buyerRefund);
                userDAO.updateBalance(con, buyer.getUserId(), buyer.getBalance());
            }

            // Zero out locked funds and complete contract
            contract.setLockedFunds(BigDecimal.ZERO);
            contract.setStatus(ContractStatus.COMPLETED);
            contractDAO.updateLockedFunds(con, contractId, BigDecimal.ZERO);
            contractDAO.updateStatus(con, contractId, ContractStatus.COMPLETED);

            int buyerPct = 100 - sellerPercentage;
            String info = String.format("Dispute resolved (%d%% Seller / %d%% Buyer). Seller Net: %s, Buyer Refund: %s, Fee: %s",
                    sellerPercentage, buyerPct, sellerNet, buyerRefund, platformFee);
            int actorId = sellerPercentage >= 50 ? contract.getSeller().getUserId() : contract.getBuyer().getUserId();
            ledgerDAO.recordEntry(con, contractId, actorId, "RESOLVE_DISPUTE", remainingFunds, platformFee, info);

            con.commit();
        } catch (Exception ex) {
            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            } else if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            } else {
                throw new RuntimeException("Unexpected error during dispute resolution: " + ex.getMessage(), ex);
            }
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }

    public void reclaimExpiredContract(int contractId) throws SQLException {
        Connection con = null;
        try {
            con = DBconnection.getConnection();
            con.setAutoCommit(false);

            EscrowContract contract = contractDAO.findById(con, contractId);
            if (contract == null) {
                throw new IllegalArgumentException("Contract #" + contractId + " not found.");
            }
            if (contract.getStatus() != ContractStatus.FUNDED) {
                throw new IllegalStateException("Only FUNDED contracts can be reclaimed on expiry. Current status: " + contract.getStatus());
            }

            boolean hasOverdue = false;
            for (Milestone m : contract.getMilestones()) {
                if (m.isOverdue()) {
                    hasOverdue = true;
                    break;
                }
            }
            if (!hasOverdue) {
                throw new IllegalStateException("Contract #" + contractId + " has no overdue unreleased milestones.");
            }

            BigDecimal remainingFunds = contract.getLockedFunds() != null ? contract.getLockedFunds() : BigDecimal.ZERO;
            user buyer = userDAO.findById(con, contract.getBuyer().getUserId());
            if (buyer == null) {
                throw new IllegalStateException("Buyer not found for contract #" + contractId);
            }

            if (remainingFunds.compareTo(BigDecimal.ZERO) > 0) {
                buyer.deposit(remainingFunds);
                userDAO.updateBalance(con, buyer.getUserId(), buyer.getBalance());
            }

            contract.setLockedFunds(BigDecimal.ZERO);
            contract.setStatus(ContractStatus.COMPLETED);
            contractDAO.updateLockedFunds(con, contractId, BigDecimal.ZERO);
            contractDAO.updateStatus(con, contractId, ContractStatus.COMPLETED);

            ledgerDAO.recordEntry(con, contractId, buyer.getUserId(), "AUTO_EXPIRE_REFUND", remainingFunds, BigDecimal.ZERO,
                    "Contract #" + contractId + " reclaimed due to overdue milestone(s). Refunded " + remainingFunds + " to Buyer #" + buyer.getUserId());

            con.commit();
        } catch (Exception ex) {
            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
            }
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            } else if (ex instanceof RuntimeException) {
                throw (RuntimeException) ex;
            } else {
                throw new RuntimeException("Unexpected error during contract expiry reclaim: " + ex.getMessage(), ex);
            }
        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException closeEx) {
                    closeEx.printStackTrace();
                }
            }
        }
    }
}

