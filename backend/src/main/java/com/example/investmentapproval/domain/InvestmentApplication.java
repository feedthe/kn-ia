package com.example.investmentapproval.domain;

import com.example.investmentapproval.exception.DecisionConflictException;
import com.example.investmentapproval.exception.SelfDecisionException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * An Investment Application (IA) and its approval state machine.
 *
 * <p>The approval rules live here, not in the service, so they can be unit tested without
 * Spring or a database:
 * <ul>
 *   <li>The number of required approvals is fixed when the IA is created ({@link ApprovalPolicy}).</li>
 *   <li>Decisions are only accepted while the IA is {@link ApplicationStatus#PENDING}.</li>
 *   <li>The requester cannot decide on their own IA, and each approver decides at most once.</li>
 *   <li>A single rejection rejects the IA. It is approved once it has the required number of approvals.</li>
 * </ul>
 */
@Entity
@Table(name = "investment_application")
public class InvestmentApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    /** The category is implied by the cost center, so it is not stored twice. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cost_center_id", nullable = false)
    private CostCenter costCenter;

    @Column(nullable = false, length = 100)
    private String requester;

    @Column(name = "required_approvals", nullable = false)
    private int requiredApprovals;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "finalized_at")
    private Instant finalizedAt;

    /**
     * Optimistic locking, as a safety net against lost updates to this row. It does NOT protect the
     * approval flow by itself: adding a {@link Decision} inserts a child row and does not change this
     * version, so concurrent approvals would all pass. That is why decisions take a row lock
     * ({@code findByIdForUpdate}); {@code ConcurrentDecisionTest} fails without it.
     */
    @Version
    private long version;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("decidedAt ASC, id ASC")
    private List<Decision> decisions = new ArrayList<>();

    protected InvestmentApplication() {
    }

    public InvestmentApplication(String title, String description, BigDecimal amount, String currency,
                                 CostCenter costCenter, String requester, Instant createdAt) {
        this.title = title;
        this.description = description;
        this.amount = amount.setScale(2, RoundingMode.UNNECESSARY); // validated to have at most 2 decimals
        this.currency = currency;
        this.costCenter = costCenter;
        this.requester = requester;
        this.requiredApprovals = ApprovalPolicy.requiredApprovals(amount);
        this.status = ApplicationStatus.PENDING;
        this.createdAt = createdAt;
    }

    /**
     * Records an approver's decision and moves the IA to its final status when the rules say so.
     *
     * @throws DecisionConflictException if the IA is already final or the approver has already decided
     * @throws SelfDecisionException     if the approver is the requester
     */
    public Decision recordDecision(String approver, DecisionType type, String comment, Instant decidedAt) {
        if (status.isFinal()) {
            throw new DecisionConflictException("Application " + id + " is already " + status);
        }
        if (requester.equals(approver)) {
            throw new SelfDecisionException();
        }
        if (hasDecisionBy(approver)) {
            throw new DecisionConflictException("User " + approver + " has already decided on application " + id);
        }

        Decision decision = new Decision(this, approver, type, comment, decidedAt);
        decisions.add(decision);

        if (type == DecisionType.REJECT) {
            finish(ApplicationStatus.REJECTED, decidedAt);
        } else if (approvalCount() >= requiredApprovals) {
            finish(ApplicationStatus.APPROVED, decidedAt);
        }
        return decision;
    }

    /** True if the given user would be allowed to record a decision right now (role checks aside). */
    public boolean canBeDecidedBy(String username) {
        return status == ApplicationStatus.PENDING && !requester.equals(username) && !hasDecisionBy(username);
    }

    public boolean isRequestedBy(String username) {
        return requester.equals(username);
    }

    public int approvalCount() {
        return (int) decisions.stream().filter(d -> d.getType() == DecisionType.APPROVE).count();
    }

    private boolean hasDecisionBy(String username) {
        return decisions.stream().anyMatch(d -> d.getApprover().equals(username));
    }

    private void finish(ApplicationStatus finalStatus, Instant at) {
        this.status = finalStatus;
        this.finalizedAt = at;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public CostCenter getCostCenter() {
        return costCenter;
    }

    public Category getCategory() {
        return costCenter.getCategory();
    }

    public String getRequester() {
        return requester;
    }

    public int getRequiredApprovals() {
        return requiredApprovals;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getFinalizedAt() {
        return finalizedAt;
    }

    public List<Decision> getDecisions() {
        return List.copyOf(decisions);
    }
}
