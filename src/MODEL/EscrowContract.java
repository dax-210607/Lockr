package MODEL;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class EscrowContract {
    private final int contractId;
    private final user buyer;
    private final user seller;
    private final List<Milestone> milestones;
    private ContractStatus status;
    private BigDecimal lockedFunds;

    public EscrowContract(int contractId, user buyer, user seller) {
        if (buyer == null || seller == null) {
            throw new IllegalArgumentException("Buyer and seller cannot be null.");
        }
        if (buyer.getUserId() == seller.getUserId()) {
            throw new IllegalArgumentException("Buyer and seller cannot be the same user.");
        }
        this.contractId = contractId;
        this.buyer = buyer;
        this.seller = seller;
        this.milestones = new ArrayList<>();
        this.status = ContractStatus.CREATED;
        this.lockedFunds = BigDecimal.ZERO;
    }

    public void addMilestone(Milestone milestone) {
        if (this.status != ContractStatus.CREATED) {
            throw new IllegalStateException("Cannot add milestones after contract is funded.");
        }
        this.milestones.add(milestone);
    }

    public BigDecimal getTotalContractValue() {
        BigDecimal total = BigDecimal.ZERO;
        for (Milestone m : milestones) {
            total = total.add(m.getAmount());
        }
        return total;
    }

    public boolean areAllMilestonesReleased() {
        if (milestones.isEmpty())
            return false;
        for (Milestone m : milestones) {
            if (!m.isReleased())
                return false;
        }
        return true;
    }

    public Milestone getMilestoneById(int milestoneId) {
        for (Milestone m : milestones) {
            if (m.getMilestoneId() == milestoneId) {
                return m;
            }
        }
        return null;
    }

    // Getters & Setters
    public int getContractId() {
        return contractId;
    }

    public user getBuyer() {
        return buyer;
    }

    public user getSeller() {
        return seller;
    }

    public List<Milestone> getMilestones() {
        return milestones;
    }

    public ContractStatus getStatus() {
        return status;
    }

    public BigDecimal getLockedFunds() {
        return lockedFunds;
    }

    public void setStatus(ContractStatus status) {
        this.status = status;
    }

    public void setLockedFunds(BigDecimal lockedFunds) {
        this.lockedFunds = lockedFunds;
    }

    @Override
    public String toString() {
        return "EscrowContract{id=" + contractId + ", buyer=" + buyer.getName() +
                ", seller=" + seller.getName() + ", status=" + status +
                ", lockedFunds=" + lockedFunds + ", milestones=" + milestones.size() + "}";
    }
}