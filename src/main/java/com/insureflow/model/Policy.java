package com.insureflow.model;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Base class for every insurance policy.
 *
 * OOP ideas used here:
 *  - Abstraction: every policy must say how to calculate its own premium.
 *  - Encapsulation: status can only change through the methods below, which
 *    enforce the business rules.
 *  - Polymorphism: services call calculatePremium() without knowing whether
 *    the policy is Auto or Home.
 */
public abstract class Policy {
    private final String policyNumber;
    private final Customer holder;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final BigDecimal coverageLimit;
    private final BigDecimal deductible;
    private PolicyStatus status = PolicyStatus.QUOTED;

    protected Policy(String policyNumber, Customer holder, LocalDate startDate,
                     int termMonths, BigDecimal coverageLimit, BigDecimal deductible) {
        if (termMonths <= 0) throw new ValidationException("Term must be positive");
        if (coverageLimit.signum() <= 0) throw new ValidationException("Coverage limit must be positive");
        if (deductible.signum() < 0 || deductible.compareTo(coverageLimit) >= 0) {
            throw new ValidationException("Deductible must be >= 0 and below the coverage limit");
        }
        this.policyNumber = policyNumber;
        this.holder = holder;
        this.startDate = startDate;
        this.endDate = startDate.plusMonths(termMonths);
        this.coverageLimit = coverageLimit;
        this.deductible = deductible;
    }

    /** Each policy type prices its own risk. */
    protected abstract BigDecimal basePremium();

    /** Risk multiplier for this policy (e.g. driver age, property age). */
    protected abstract BigDecimal riskFactor();

    public abstract PolicyType getType();

    /** Annual premium = base premium x risk factor, rounded to 2 decimals. */
    public final BigDecimal calculatePremium() {
        return basePremium().multiply(riskFactor()).setScale(2, RoundingMode.HALF_UP);
    }

    public void activate() {
        if (status != PolicyStatus.QUOTED) {
            throw new InvalidStateException("Only a QUOTED policy can be activated, current: " + status);
        }
        status = PolicyStatus.ACTIVE;
    }

    public void cancel() {
        if (status != PolicyStatus.ACTIVE) {
            throw new InvalidStateException("Only an ACTIVE policy can be cancelled, current: " + status);
        }
        status = PolicyStatus.CANCELLED;
    }

    public void expireIfEnded(LocalDate today) {
        if (status == PolicyStatus.ACTIVE && !today.isBefore(endDate)) {
            status = PolicyStatus.EXPIRED;
        }
    }

    /** True if the policy is active and the date is inside its term. */
    public boolean isInForceOn(LocalDate date) {
        return status == PolicyStatus.ACTIVE
                && !date.isBefore(startDate) && date.isBefore(endDate);
    }

    public String getPolicyNumber() { return policyNumber; }
    public Customer getHolder() { return holder; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getCoverageLimit() { return coverageLimit; }
    public BigDecimal getDeductible() { return deductible; }
    public PolicyStatus getStatus() { return status; }

    /** Used only when loading a saved policy from the database. */
    public void restoreStatus(PolicyStatus saved) { this.status = saved; }

    @Override
    public String toString() {
        return getType() + " " + policyNumber + " (" + status + ")";
    }
}
