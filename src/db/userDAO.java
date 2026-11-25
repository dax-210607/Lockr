package db;

import MODEL.user;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class userDAO {

    public void createUser(user user) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            createUser(con, user);
        }
    }

    public void createUser(Connection con, user user) throws SQLException {
        String sql = "INSERT INTO users (user_id, name, balance) VALUES (?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, user.getUserId());
            ps.setString(2, user.getName());
            ps.setBigDecimal(3, user.getBalance());
            ps.executeUpdate();
        }
    }


    public user findById(int userId) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return findById(con, userId);
        }
    }


    public user findById(Connection con, int userId) throws SQLException {
        String sql = "SELECT user_id, name, balance FROM users WHERE user_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new user(
                            rs.getInt("user_id"),
                            rs.getString("name"),
                            rs.getBigDecimal("balance")
                    );
                }
                return null;
            }
        }
    }

    public boolean updateBalance(int userId, BigDecimal newBalance) throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return updateBalance(con, userId, newBalance);
        }
    }

    public boolean updateBalance(Connection con, int userId, BigDecimal newBalance) throws SQLException {
        String sql = "UPDATE users SET balance = ? WHERE user_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBigDecimal(1, newBalance);
            ps.setInt(2, userId);
            int rowsAffected = ps.executeUpdate();
            return rowsAffected > 0;
        }
    }

    public List<user> getAllUsers() throws SQLException {
        try (Connection con = DBconnection.getConnection()) {
            return getAllUsers(con);
        }
    }

    public List<user> getAllUsers(Connection con) throws SQLException {
        List<user> users = new ArrayList<>();
        String sql = "SELECT user_id, name, balance FROM users ORDER BY user_id ASC";
        try (PreparedStatement ps = con.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(new user(
                        rs.getInt("user_id"),
                        rs.getString("name"),
                        rs.getBigDecimal("balance")));
            }
        }
        return users;
    }
}
