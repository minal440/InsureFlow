package com.insureflow;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.ValidationException;
import com.insureflow.model.Invoice;
import com.insureflow.model.Policy;
import com.insureflow.repository.InMemoryPolicyRepository;
import com.insureflow.service.BillingService;
import com.insureflow.service.PolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillingServiceTest {
    private InMemoryPolicyRepository repo;
    private BillingService billing;
    private PolicyService policies;

    @BeforeEach
    void setUp() {
        repo = new InMemoryPolicyRepository();
        billing = new BillingService(repo);
        policies = new PolicyService(repo, billing);
    }

    @Test
    void quarterlyPlanCreatesFourEqualInvoices() {
        policies.issue(TestData.auto("P1", 30), 4);
        List<Invoice> invoices = repo.findInvoicesByPolicy("P1");
        assertEquals(4, invoices.size());
        invoices.forEach(i -> assertEquals(new BigDecimal("6000.00"), i.getAmount()));
        assertEquals(TestData.START.plusMonths(3), invoices.get(1).getDueDate());
    }

    @Test
    void roundingRemainderGoesOnLastInstalment() {
        // Vehicle 3,33,333 -> premium 9,999.99, which does not split evenly into 12.
        Policy p = new com.insureflow.model.AutoPolicy("P2", TestData.customer("C9", 30), TestData.START, 12,
                new BigDecimal("200000"), new BigDecimal("1000"), new BigDecimal("333333"));
        policies.issue(p, 12);
        List<Invoice> invoices = repo.findInvoicesByPolicy("P2");
        BigDecimal total = invoices.stream().map(Invoice::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("9999.99"), total, "instalments must add up to the premium exactly");
        assertEquals(new BigDecimal("833.33"), invoices.get(0).getAmount());
        assertEquals(new BigDecimal("833.36"), invoices.get(11).getAmount());
    }

    @Test
    void unsupportedPlanIsRejected() {
        assertThrows(ValidationException.class, () -> policies.issue(TestData.auto("P3", 30), 5));
    }

    @Test
    void paymentReducesOutstandingBalance() {
        policies.issue(TestData.auto("P4", 30), 4);
        billing.pay("P4", 1, new BigDecimal("6000.00"));
        assertEquals(new BigDecimal("18000.00"), billing.outstandingBalance("P4"));
    }

    @Test
    void partialPaymentIsRejected() {
        policies.issue(TestData.auto("P5", 30), 4);
        assertThrows(ValidationException.class, () -> billing.pay("P5", 1, new BigDecimal("100")));
    }

    @Test
    void cannotPaySameInvoiceTwice() {
        policies.issue(TestData.auto("P6", 30), 4);
        billing.pay("P6", 1, new BigDecimal("6000.00"));
        assertThrows(InvalidStateException.class, () -> billing.pay("P6", 1, new BigDecimal("6000.00")));
    }

    @Test
    void unpaidPastDueInvoicesAreOverdue() {
        policies.issue(TestData.auto("P7", 30), 4);         // started 3 months ago
        List<Invoice> overdue = billing.overdueInvoices("P7", LocalDate.now());
        assertEquals(1, overdue.size());
        assertEquals(1, overdue.get(0).getInstallmentNo());
    }

    @Test
    void cancellingPolicyCancelsOpenInvoices() {
        policies.issue(TestData.auto("P8", 30), 4);
        billing.pay("P8", 1, new BigDecimal("6000.00"));
        policies.cancel("P8");
        assertEquals(BigDecimal.ZERO, billing.outstandingBalance("P8"));
        assertTrue(repo.findInvoicesByPolicy("P8").stream()
                .skip(1).allMatch(i -> i.getStatus() == Invoice.Status.CANCELLED));
    }
}
