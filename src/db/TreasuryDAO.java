package db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TreasuryDAO {

    public void addRevenue(BigDecimal amount) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            addRevenue(con, amount);
        }
    }

    public void addRevenue(Connection con, BigDecimal amount) throws SQLException {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        String sql = "UPDATE platform_treasury SET total_revenue = total_revenue + ? WHERE treasury_id = 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            int rows = ps.executeUpdate();
            if (rows == 0) {
                String insertSql = "INSERT INTO platform_treasury (treasury_id, total_revenue) VALUES (1, ?)";
                try (PreparedStatement ins = con.prepareStatement(insertSql)) {
                    ins.setBigDecimal(1, amount);
                    ins.executeUpdate();
                }
            }
        }
    }

    public BigDecimal getTotalRevenue() throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return getTotalRevenue(con);
        }
    }

    public BigDecimal getTotalRevenue(Connection con) throws SQLException {
        String sql = "SELECT total_revenue FROM platform_treasury WHERE treasury_id = 1";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                BigDecimal rev = rs.getBigDecimal("total_revenue");
                return rev != null ? rev : BigDecimal.ZERO;
            }
            return BigDecimal.ZERO;
        }
    }
}
