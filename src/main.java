import db.userDAO;
import MODEL.user;
import java.math.BigDecimal;
import java.sql.SQLException;

public class main {
    public static void main(String[] args) {
        userDAO userDAO = new userDAO();

        try {
            // 1. Insert sample users only if they aren't already in MySQL
            if (userDAO.findById(1) == null) {
                userDAO.createUser(new user(1, "Daksh", new BigDecimal("5000.00")));
            }
            if (userDAO.findById(2) == null) {
                userDAO.createUser(new user(2, "Dev", new BigDecimal("0.00")));
            }

            // 2. Fetch both users from MySQL
            user buyer = userDAO.findById(1);
            user seller = userDAO.findById(2);
            System.out.println("Loaded from DB -> " + buyer + " | " + seller);

            // 3. Transfer 1500.00 using User wallet logic and save to MySQL
            BigDecimal amount = new BigDecimal("1500.00");
            buyer.Withdraw(amount);
            seller.deposit(amount);

            userDAO.updateBalance(buyer.getUserId(), buyer.getBalance());
            userDAO.updateBalance(seller.getUserId(), seller.getBalance());

            // 4. Reload from MySQL to confirm changes persisted
            System.out.println("After Update   -> " + userDAO.findById(1) + " | " + userDAO.findById(2));

        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }
}