package db;

import MODEL.LedgerEntry;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class LedgerDAO {

    public void recordEntry(int contractId, int userId, String action, BigDecimal amount, BigDecimal fee, String description) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            recordEntry(con, contractId, userId, action, amount, fee, description);
        }
    }

    public void recordEntry(Connection con, int contractId, int userId, String action, BigDecimal amount, BigDecimal fee, String description) throws SQLException {
        String sql = "INSERT INTO ledger (contract_id, user_id, action, amount, fee, description) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (contractId > 0) {
                ps.setInt(1, contractId);
            } else {
                ps.setNull(1, java.sql.Types.INTEGER);
            }

            if (userId > 0) {
                ps.setInt(2, userId);
            } else {
                ps.setNull(2, java.sql.Types.INTEGER);
            }

            ps.setString(3, action);
            ps.setBigDecimal(4, amount != null ? amount : BigDecimal.ZERO);
            ps.setBigDecimal(5, fee != null ? fee : BigDecimal.ZERO);
            ps.setString(6, description);
            ps.executeUpdate();
        }
    }

    public List<LedgerEntry> getEntriesByContractId(int contractId) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return getEntriesByContractId(con, contractId);
        }
    }

    public List<LedgerEntry> getEntriesByContractId(Connection con, int contractId) throws SQLException {
        List<LedgerEntry> entries = new ArrayList<>();
        String sql = "SELECT entry_id, contract_id, user_id, action, amount, fee, description, created_at FROM ledger WHERE contract_id = ? ORDER BY entry_id ASC";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, contractId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(mapResultSetToEntry(rs));
                }
            }
        }
        return entries;
    }

    public List<LedgerEntry> getAllEntries() throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return getAllEntries(con);
        }
    }

    public List<LedgerEntry> getAllEntries(Connection con) throws SQLException {
        List<LedgerEntry> entries = new ArrayList<>();
        String sql = "SELECT entry_id, contract_id, user_id, action, amount, fee, description, created_at FROM ledger ORDER BY entry_id ASC";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                entries.add(mapResultSetToEntry(rs));
            }
        }
        return entries;
    }

    private LedgerEntry mapResultSetToEntry(ResultSet rs) throws SQLException {
        int entryId = rs.getInt("entry_id");
        int contractId = rs.getInt("contract_id");
        int userId = rs.getInt("user_id");
        String action = rs.getString("action");
        BigDecimal amount = rs.getBigDecimal("amount");
        BigDecimal fee = rs.getBigDecimal("fee");
        String description = rs.getString("description");
        Timestamp timestamp = rs.getTimestamp("created_at");

        return new LedgerEntry(entryId, contractId, userId, action, amount, fee, description, timestamp);
    }
}

