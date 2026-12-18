package com.insureflow.service;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.NotFoundException;
import com.insureflow.exception.ValidationException;
import com.insureflow.model.Claim;
import com.insureflow.model.ClaimStatus;
import com.insureflow.model.Policy;
import com.insureflow.repository.PolicyRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

/** Claim intake, review and payout. Mirrors Guidewire ClaimCenter. */
public class ClaimService {
    private final PolicyRepository repo;
    private final AtomicInteger sequence = new AtomicInteger(1000);

    public ClaimService(PolicyRepository repo) {
        this.repo = repo;
    }

    /**
     * First Notice of Loss (FNOL): registers a new claim.
     * Rejects it straight away if the policy was not in force on the loss date.
     */
    public Claim fileClaim(String policyNumber, LocalDate lossDate, BigDecimal amount, String description) {
        if (amount == null || amount.signum() <= 0) throw new ValidationException("Claim amount must be positive");
        if (lossDate.isAfter(LocalDate.now())) throw new ValidationException("Loss date cannot be in the future");
        Policy policy = repo.findPolicy(policyNumber)
                .orElseThrow(() -> new NotFoundException("Policy not found: " + policyNumber));

        Claim claim = new Claim("CLM-" + sequence.incrementAndGet(), policyNumber, lossDate, amount, description);
        if (!policy.isInForceOn(lossDate)) {
            claim.moveTo(ClaimStatus.REJECTED, "policy not in force on loss date");
        }
        repo.saveClaim(claim);
        return claim;
    }

    public void startReview(String claimNumber) {
        Claim claim = get(claimNumber);
        claim.moveTo(ClaimStatus.UNDER_REVIEW, "assigned to adjuster");
        repo.saveClaim(claim);
    }

    /**
     * Approves a claim. Payout = claimed amount - deductible, capped at the
     * coverage limit still available after earlier payouts on this policy.
     */
    public BigDecimal approve(String claimNumber) {
        Claim claim = get(claimNumber);
        Policy policy = repo.findPolicy(claim.getPolicyNumber()).orElseThrow();

        BigDecimal afterDeductible = claim.getClaimedAmount().subtract(policy.getDeductible());
        if (afterDeductible.signum() <= 0) {
            claim.moveTo(ClaimStatus.REJECTED, "amount below deductible");
            repo.saveClaim(claim);
            return BigDecimal.ZERO;
        }
        BigDecimal alreadyPaid = repo.findClaimsByPolicy(policy.getPolicyNumber()).stream()
                .filter(c -> !c.getClaimNumber().equals(claimNumber))
                .filter(c -> c.getStatus() == ClaimStatus.APPROVED || c.getStatus() == ClaimStatus.PAID)
                .map(Claim::getApprovedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remainingLimit = policy.getCoverageLimit().subtract(alreadyPaid);
        if (remainingLimit.signum() <= 0) {
            claim.moveTo(ClaimStatus.REJECTED, "coverage limit exhausted");
            repo.saveClaim(claim);
            return BigDecimal.ZERO;
        }
        BigDecimal payout = afterDeductible.min(remainingLimit);
        claim.approve(payout, "approved for " + payout);
        repo.saveClaim(claim);
        return payout;
    }

    public void reject(String claimNumber, String reason) {
        Claim claim = get(claimNumber);
        claim.moveTo(ClaimStatus.REJECTED, reason);
        repo.saveClaim(claim);
    }

    public void pay(String claimNumber) {
        Claim claim = get(claimNumber);
        if (claim.getStatus() != ClaimStatus.APPROVED) {
            throw new InvalidStateException("Only APPROVED claims can be paid");
        }
        claim.moveTo(ClaimStatus.PAID, "paid " + claim.getApprovedAmount());
        repo.saveClaim(claim);
    }

    public Claim get(String claimNumber) {
        return repo.findClaim(claimNumber)
                .orElseThrow(() -> new NotFoundException("Claim not found: " + claimNumber));
    }
}
