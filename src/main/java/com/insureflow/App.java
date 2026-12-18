package com.insureflow;

import com.insureflow.model.AutoPolicy;
import com.insureflow.model.Claim;
import com.insureflow.model.Customer;
import com.insureflow.model.HomePolicy;
import com.insureflow.model.Policy;
import com.insureflow.repository.InMemoryPolicyRepository;
import com.insureflow.repository.PolicyRepository;
import com.insureflow.service.BillingService;
import com.insureflow.service.ClaimService;
import com.insureflow.service.PolicyService;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Demo: issue two policies, bill them, and run a claim through its workflow. */
public class App {
    public static void main(String[] args) {
        PolicyRepository repo = new InMemoryPolicyRepository();
        BillingService billing = new BillingService(repo);
        PolicyService policies = new PolicyService(repo, billing);
        ClaimService claims = new ClaimService(repo);

        LocalDate start = LocalDate.now().minusMonths(2);
        Customer asha = new Customer("C1", "Asha Rao", LocalDate.of(1998, 5, 14));
        Customer vikram = new Customer("C2", "Vikram Joshi", LocalDate.of(1975, 1, 2));

        Policy auto = new AutoPolicy("AUT-001", asha, start, 12,
                new BigDecimal("500000"), new BigDecimal("5000"), new BigDecimal("800000"));
        Policy home = new HomePolicy("HOM-001", vikram, start, 12,
                new BigDecimal("4000000"), new BigDecimal("25000"), new BigDecimal("6000000"), 35, true);

        policies.issue(auto, 4);
        policies.issue(home, 12);
        System.out.println(auto + "  annual premium = " + auto.calculatePremium());
        System.out.println(home + "  annual premium = " + home.calculatePremium());

        billing.pay("AUT-001", 1, repo.findInvoicesByPolicy("AUT-001").get(0).getAmount());
        System.out.println("AUT-001 outstanding = " + billing.outstandingBalance("AUT-001"));

        Claim claim = claims.fileClaim("AUT-001", LocalDate.now().minusDays(3),
                new BigDecimal("42000"), "Rear bumper damage");
        claims.startReview(claim.getClaimNumber());
        BigDecimal payout = claims.approve(claim.getClaimNumber());
        claims.pay(claim.getClaimNumber());
        System.out.println(claim.getClaimNumber() + " payout = " + payout);
        claim.getHistory().forEach(h -> System.out.println("   " + h));
    }
}
