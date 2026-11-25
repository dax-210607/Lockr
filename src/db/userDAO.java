package db;

import MODEL.user;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class userDAO {
    public void createUser(user user) throws SQLException {
        String sql = "INSERT INTO users (user_id, name, balance) VALUES (?, ?, ?)";

        try (Connection con = DBconnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, user.getUserId());       // 1st ? -> user_id
            ps.setString(2, user.getName());      // 2nd ? -> name
            ps.setBigDecimal(3, user.getBalance()); // 3rd ? -> balance

            ps.executeUpdate(); // Runs INSERT and returns row count
        }
    }
    public user findById(int userId) throws SQLException {
        String sql = "SELECT user_id, name, balance FROM users WHERE user_id = ?";

        try (Connection con = DBconnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new user(
                            rs.getInt("user_id"),
                            rs.getString("name"),
                            rs.getBigDecimal("balance")
                    );
                }
                return null; // No user found with that ID
            }
        }
    }

    public boolean updateBalance(int userId, BigDecimal newBalance) throws SQLException {
        String sql = "UPDATE users SET balance = ? WHERE user_id = ?";

        try (Connection con = DBconnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setBigDecimal(1, newBalance); // 1st ? -> balance
            ps.setInt(2, userId);            // 2nd ? -> user_id

            int rowsAffected = ps.executeUpdate();
            return rowsAffected > 0;
        }
    }


    // We will add our 3 SQL methods here
}

