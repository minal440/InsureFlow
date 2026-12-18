package com.insureflow.repository;

import com.insureflow.model.Claim;
import com.insureflow.model.Invoice;
import com.insureflow.model.Policy;

import java.util.List;
import java.util.Optional;

/**
 * Storage for policies, claims and invoices.
 * Services depend on this interface, not on a database, so the same code
 * runs against the in-memory store (tests) or SQL via JDBC.
 */
public interface PolicyRepository {
    void savePolicy(Policy policy);
    Optional<Policy> findPolicy(String policyNumber);
    List<Policy> findPoliciesByCustomer(String customerId);

    void saveClaim(Claim claim);
    Optional<Claim> findClaim(String claimNumber);
    List<Claim> findClaimsByPolicy(String policyNumber);

    void saveInvoice(Invoice invoice);
    List<Invoice> findInvoicesByPolicy(String policyNumber);
}
