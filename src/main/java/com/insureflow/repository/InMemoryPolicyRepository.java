package com.insureflow.repository;

import com.insureflow.model.Claim;
import com.insureflow.model.Invoice;
import com.insureflow.model.Policy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Simple storage in HashMaps. Used by unit tests and the demo. */
public class InMemoryPolicyRepository implements PolicyRepository {
    private final Map<String, Policy> policies = new LinkedHashMap<>();
    private final Map<String, Claim> claims = new LinkedHashMap<>();
    private final Map<String, Invoice> invoices = new LinkedHashMap<>();

    @Override
    public void savePolicy(Policy policy) { policies.put(policy.getPolicyNumber(), policy); }

    @Override
    public Optional<Policy> findPolicy(String policyNumber) {
        return Optional.ofNullable(policies.get(policyNumber));
    }

    @Override
    public List<Policy> findPoliciesByCustomer(String customerId) {
        return policies.values().stream()
                .filter(p -> p.getHolder().getId().equals(customerId))
                .toList();
    }

    @Override
    public void saveClaim(Claim claim) { claims.put(claim.getClaimNumber(), claim); }

    @Override
    public Optional<Claim> findClaim(String claimNumber) {
        return Optional.ofNullable(claims.get(claimNumber));
    }

    @Override
    public List<Claim> findClaimsByPolicy(String policyNumber) {
        return claims.values().stream()
                .filter(c -> c.getPolicyNumber().equals(policyNumber))
                .toList();
    }

    @Override
    public void saveInvoice(Invoice invoice) { invoices.put(invoice.getInvoiceNumber(), invoice); }

    @Override
    public List<Invoice> findInvoicesByPolicy(String policyNumber) {
        List<Invoice> result = new ArrayList<>();
        for (Invoice inv : invoices.values()) {
            if (inv.getPolicyNumber().equals(policyNumber)) result.add(inv);
        }
        result.sort(Comparator.comparingInt(Invoice::getInstallmentNo));
        return result;
    }
}
