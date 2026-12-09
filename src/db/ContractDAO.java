package db;

import MODEL.ContractStatus;
import MODEL.EscrowContract;
import MODEL.Milestone;
import MODEL.user;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ContractDAO {

    private final userDAO userDAO = new userDAO();

    public void createContract(EscrowContract contract) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            createContract(con, contract);
        }
    }

    public void createContract(Connection con, EscrowContract contract) throws SQLException {
        String sqlContract = "INSERT INTO contracts (contract_id, buyer_id, seller_id, status, locked_funds) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sqlContract)) {
            ps.setInt(1, contract.getContractId());
            ps.setInt(2, contract.getBuyer().getUserId());
            ps.setInt(3, contract.getSeller().getUserId());
            ps.setString(4, contract.getStatus().name());
            ps.setBigDecimal(5, contract.getLockedFunds());
            ps.executeUpdate();
        }

        // Insert existing milestones if any
        for (Milestone m : contract.getMilestones()) {
            addMilestone(con, contract.getContractId(), m);
        }
    }

    public void addMilestone(int contractId, Milestone milestone) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            addMilestone(con, contractId, milestone);
        }
    }

    public void addMilestone(Connection con, int contractId, Milestone milestone) throws SQLException {
        String sql = "INSERT INTO milestones (milestone_id, contract_id, title, amount, released, due_date) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, milestone.getMilestoneId());
            ps.setInt(2, contractId);
            ps.setString(3, milestone.getTitle());
            ps.setBigDecimal(4, milestone.getAmount());
            ps.setBoolean(5, milestone.isReleased());
            if (milestone.getDueDate() != null) {
                ps.setDate(6, java.sql.Date.valueOf(milestone.getDueDate()));
            } else {
                ps.setNull(6, java.sql.Types.DATE);
            }
            ps.executeUpdate();
        }
    }

    public EscrowContract findById(int contractId) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return findById(con, contractId);
        }
    }

    public EscrowContract findById(Connection con, int contractId) throws SQLException {
        String sqlContract = "SELECT contract_id, buyer_id, seller_id, status, locked_funds FROM contracts WHERE contract_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sqlContract)) {
            ps.setInt(1, contractId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                int buyerId = rs.getInt("buyer_id");
                int sellerId = rs.getInt("seller_id");
                String statusStr = rs.getString("status");
                BigDecimal lockedFunds = rs.getBigDecimal("locked_funds");

                user buyer = userDAO.findById(con, buyerId);
                user seller = userDAO.findById(con, sellerId);

                if (buyer == null || seller == null) {
                    throw new IllegalStateException("Buyer or Seller referenced by contract #" + contractId + " does not exist.");
                }

                EscrowContract contract = new EscrowContract(contractId, buyer, seller);

                // Fetch milestones before setting final status (since addMilestone requires CREATED)
                String sqlMilestones = "SELECT milestone_id, title, amount, released, due_date FROM milestones WHERE contract_id = ? ORDER BY milestone_id ASC";
                try (PreparedStatement psMilestones = con.prepareStatement(sqlMilestones)) {
                    psMilestones.setInt(1, contractId);
                    try (ResultSet rsMilestone = psMilestones.executeQuery()) {
                        while (rsMilestone.next()) {
                            java.sql.Date sqlDate = rsMilestone.getDate("due_date");
                            Milestone m = new Milestone(
                                    rsMilestone.getInt("milestone_id"),
                                    rsMilestone.getString("title"),
                                    rsMilestone.getBigDecimal("amount"),
                                    sqlDate != null ? sqlDate.toLocalDate() : null
                            );
                            m.setReleased(rsMilestone.getBoolean("released"));
                            contract.addMilestone(m);
                        }
                    }
                }

                contract.setStatus(ContractStatus.valueOf(statusStr));
                contract.setLockedFunds(lockedFunds != null ? lockedFunds : BigDecimal.ZERO);
                return contract;
            }
        }
    }

    public boolean updateStatus(int contractId, ContractStatus status) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return updateStatus(con, contractId, status);
        }
    }

    public boolean updateStatus(Connection con, int contractId, ContractStatus status) throws SQLException {
        String sql = "UPDATE contracts SET status = ? WHERE contract_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, contractId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateLockedFunds(int contractId, BigDecimal lockedFunds) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return updateLockedFunds(con, contractId, lockedFunds);
        }
    }

    public boolean updateLockedFunds(Connection con, int contractId, BigDecimal lockedFunds) throws SQLException {
        String sql = "UPDATE contracts SET locked_funds = ? WHERE contract_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBigDecimal(1, lockedFunds);
            ps.setInt(2, contractId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateMilestoneStatus(int contractId, int milestoneId, boolean released) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return updateMilestoneStatus(con, contractId, milestoneId, released);
        }
    }

    public boolean updateMilestoneStatus(Connection con, int contractId, int milestoneId, boolean released) throws SQLException {
        String sql = "UPDATE milestones SET released = ? WHERE contract_id = ? AND milestone_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, released);
            ps.setInt(2, contractId);
            ps.setInt(3, milestoneId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<EscrowContract> getAllContracts() throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return getAllContracts(con);
        }
    }

    public List<EscrowContract> getAllContracts(Connection con) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT contract_id FROM contracts ORDER BY contract_id ASC";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getInt("contract_id"));
            }
        }

        List<EscrowContract> contracts = new ArrayList<>();
        for (int id : ids) {
            EscrowContract c = findById(con, id);
            if (c != null) {
                contracts.add(c);
            }
        }
        return contracts;
    }
}

