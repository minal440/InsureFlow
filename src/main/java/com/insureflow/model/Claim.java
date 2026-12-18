package com.insureflow.model;

import com.insureflow.exception.InvalidStateException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** An insurance claim and its audit history of status changes. */
public class Claim {
    private final String claimNumber;
    private final String policyNumber;
    private final LocalDate lossDate;
    private final BigDecimal claimedAmount;
    private final String description;
    private ClaimStatus status = ClaimStatus.OPEN;
    private BigDecimal approvedAmount = BigDecimal.ZERO;
    private final List<String> history = new ArrayList<>();

    public Claim(String claimNumber, String policyNumber, LocalDate lossDate,
                 BigDecimal claimedAmount, String description) {
        this.claimNumber = claimNumber;
        this.policyNumber = policyNumber;
        this.lossDate = lossDate;
        this.claimedAmount = claimedAmount;
        this.description = description;
        history.add("OPEN: claim filed");
    }

    /** The only way to change status: checks the workflow rules first. */
    public void moveTo(ClaimStatus target, String note) {
        if (!status.canMoveTo(target)) {
            throw new InvalidStateException("Claim " + claimNumber + " cannot move from "
                    + status + " to " + target);
        }
        status = target;
        history.add(target + ": " + note);
    }

    void setApprovedAmount(BigDecimal amount) { this.approvedAmount = amount; }

    /** Called by ClaimService when approving. */
    public void approve(BigDecimal payout, String note) {
        moveTo(ClaimStatus.APPROVED, note);
        setApprovedAmount(payout);
    }

    public String getClaimNumber() { return claimNumber; }
    public String getPolicyNumber() { return policyNumber; }
    public LocalDate getLossDate() { return lossDate; }
    public BigDecimal getClaimedAmount() { return claimedAmount; }
    public String getDescription() { return description; }
    public ClaimStatus getStatus() { return status; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public List<String> getHistory() { return Collections.unmodifiableList(history); }

    /** Used only when loading a saved claim from the database. */
    public void restore(ClaimStatus savedStatus, BigDecimal savedApproved) {
        this.status = savedStatus;
        this.approvedAmount = savedApproved;
    }
}
