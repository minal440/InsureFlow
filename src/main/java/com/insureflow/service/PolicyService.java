package com.insureflow.service;

import com.insureflow.exception.NotFoundException;
import com.insureflow.model.Policy;
import com.insureflow.repository.PolicyRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Policy lifecycle: issue, cancel, expire. Mirrors Guidewire PolicyCenter. */
public class PolicyService {
    private final PolicyRepository repo;
    private final BillingService billing;

    public PolicyService(PolicyRepository repo, BillingService billing) {
        this.repo = repo;
        this.billing = billing;
    }

    /** Activates a quoted policy and creates its premium instalments. */
    public Policy issue(Policy policy, int installments) {
        policy.activate();
        repo.savePolicy(policy);
        billing.createInstallments(policy, installments);
        return policy;
    }

    /** Cancels an active policy and its unpaid invoices. */
    public void cancel(String policyNumber) {
        Policy policy = get(policyNumber);
        policy.cancel();
        repo.savePolicy(policy);
        billing.cancelOpenInvoices(policyNumber);
    }

    /** Daily batch job: expire every policy whose term has ended. */
    public int expirePolicies(List<String> policyNumbers, LocalDate today) {
        int expired = 0;
        for (String number : policyNumbers) {
            Policy p = get(number);
            var before = p.getStatus();
            p.expireIfEnded(today);
            if (p.getStatus() != before) {
                repo.savePolicy(p);
                expired++;
            }
        }
        return expired;
    }

    public BigDecimal quote(Policy policy) {
        return policy.calculatePremium();
    }

    public Policy get(String policyNumber) {
        return repo.findPolicy(policyNumber)
                .orElseThrow(() -> new NotFoundException("Policy not found: " + policyNumber));
    }
}
