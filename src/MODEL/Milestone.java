package MODEL;

import java.math.BigDecimal;

public class Milestone {
    private final int milestoneId;
    private final String title;
    private final BigDecimal amount;
    private boolean released;

    public Milestone(int milestoneId, String title, BigDecimal amount) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Milestone title cannot be empty.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Milestone amount must be greater than zero.");
        }
        this.milestoneId = milestoneId;
        this.title = title;
        this.amount = amount;
        this.released = false;
    }

    public void markReleased() {
        if (this.released) {
            throw new IllegalStateException("Milestone '" + title + "' has already been released.");
        }
        this.released = true;
    }

    public int getMilestoneId() { return milestoneId; }
    public String getTitle() { return title; }
    public BigDecimal getAmount() { return amount; }
    public boolean isReleased() { return released; }

    public void setReleased(boolean released) { this.released = released; }

    @Override
    public String toString() {
        return "Milestone{id=" + milestoneId + ", title='" + title + "', amount=" + amount + ", released=" + released + "}";
    }
}