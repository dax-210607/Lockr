package MODEL;

import EXCEPTIONS.InsufficientFundsException;
import java.math.BigDecimal;

public class user {
    private int userId;
    private String name;
    private BigDecimal balance;


    public user(int userId, String name, BigDecimal balance) {
        this.userId = userId;
        this.name = name;
        this.balance = balance != null ? balance : BigDecimal.ZERO;
    }


    public void deposit(BigDecimal amt) {
        if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amt must be greater than 0");
        }this.balance=this.balance.add(amt);

    }


    public void Withdraw(BigDecimal amt) {
        withdraw(amt);
    }

    public void withdraw(BigDecimal amt) {
        if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdraw amt must be greater than 0");
        }if(this.balance.compareTo(amt)<0)

    {
        throw new InsufficientFundsException(
                "Insufficient Funds for " + name + " (Available balance: " + balance + ", Requested: " + amt + ")");
    }this.balance=this.balance.subtract(amt);
    }

    public int getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    @Override
    public String toString() {
        return "User{id=" + userId + ", name='" + name + "', balance=" + balance + "}";
    }
}
