package com.insureflow.service;

import com.insureflow.exception.NotFoundException;
import com.insureflow.exception.ValidationException;
import com.insureflow.model.Invoice;
import com.insureflow.model.Policy;
import com.insureflow.repository.PolicyRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Premium instalments and payments. Mirrors Guidewire BillingCenter. */
public class BillingService {
    private static final Set<Integer> ALLOWED_PLANS = Set.of(1, 2, 4, 12);
    private final PolicyRepository repo;

    public BillingService(PolicyRepository repo) {
        this.repo = repo;
    }

    /**
     * Splits the annual premium into equal monthly-spaced instalments.
     * Any rounding difference (paise) is added to the last instalment so the
     * total always equals the premium exactly.
     */
    public List<Invoice> createInstallments(Policy policy, int count) {
        if (!ALLOWED_PLANS.contains(count)) {
            throw new ValidationException("Instalment plan must be one of " + ALLOWED_PLANS);
        }
        BigDecimal premium = policy.calculatePremium();
        BigDecimal each = premium.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal remainder = premium.subtract(each.multiply(BigDecimal.valueOf(count)));
        int monthsBetween = 12 / count;

        List<Invoice> invoices = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            BigDecimal amount = (i == count) ? each.add(remainder) : each;
            LocalDate due = policy.getStartDate().plusMonths((long) (i - 1) * monthsBetween);
            Invoice inv = new Invoice(policy.getPolicyNumber() + "-INV" + i,
                    policy.getPolicyNumber(), i, amount, due);
            repo.saveInvoice(inv);
            invoices.add(inv);
        }
        return invoices;
    }

    public void pay(String policyNumber, int installmentNo, BigDecimal amount) {
        Invoice inv = repo.findInvoicesByPolicy(policyNumber).stream()
                .filter(i -> i.getInstallmentNo() == installmentNo)
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Invoice " + installmentNo + " not found for " + policyNumber));
        inv.pay(amount);
        repo.saveInvoice(inv);
    }

    public List<Invoice> overdueInvoices(String policyNumber, LocalDate today) {
        return repo.findInvoicesByPolicy(policyNumber).stream()
                .filter(i -> i.isOverdue(today))
                .toList();
    }

    public BigDecimal outstandingBalance(String policyNumber) {
        return repo.findInvoicesByPolicy(policyNumber).stream()
                .filter(i -> i.getStatus() == Invoice.Status.DUE)
                .map(Invoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    void cancelOpenInvoices(String policyNumber) {
        for (Invoice inv : repo.findInvoicesByPolicy(policyNumber)) {
            inv.cancel();
            repo.saveInvoice(inv);
        }
    }
}
