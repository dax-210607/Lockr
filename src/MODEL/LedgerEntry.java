package MODEL;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class LedgerEntry {
    private final int entryId;
    private final int contractId;
    private final int userId;
    private final String action;
    private final BigDecimal amount;
    private final BigDecimal fee;
    private final String description;
    private final Timestamp timestamp;

    public LedgerEntry(int entryId, int contractId, int userId, String action, BigDecimal amount, BigDecimal fee, String description, Timestamp timestamp) {
        this.entryId = entryId;
        this.contractId = contractId;
        this.userId = userId;
        this.action = action;
        this.amount = amount != null ? amount : BigDecimal.ZERO;
        this.fee = fee != null ? fee : BigDecimal.ZERO;
        this.description = description;
        this.timestamp = timestamp;
    }

    public int getEntryId() { return entryId; }
    public int getContractId() { return contractId; }
    public int getUserId() { return userId; }
    public String getAction() { return action; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getFee() { return fee; }
    public String getDescription() { return description; }
    public Timestamp getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("[%s] #%d | Action: %s | Contract: %d | User: %d | Amount: %s | Fee: %s | Info: %s",
                timestamp, entryId, action, contractId, userId, amount, fee, description);
    }
}

