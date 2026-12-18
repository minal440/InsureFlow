package com.insureflow;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.NotFoundException;
import com.insureflow.exception.ValidationException;
import com.insureflow.model.Claim;
import com.insureflow.model.ClaimStatus;
import com.insureflow.repository.InMemoryPolicyRepository;
import com.insureflow.service.BillingService;
import com.insureflow.service.ClaimService;
import com.insureflow.service.PolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClaimServiceTest {
    private InMemoryPolicyRepository repo;
    private ClaimService claims;
    private PolicyService policies;
    private final LocalDate lossDate = LocalDate.now().minusDays(5);

    @BeforeEach
    void setUp() {
        repo = new InMemoryPolicyRepository();
        BillingService billing = new BillingService(repo);
        policies = new PolicyService(repo, billing);
        claims = new ClaimService(repo);
        policies.issue(TestData.auto("POL", 30), 1);   // limit 5,00,000, deductible 5,000
    }

    private Claim reviewed(String amount) {
        Claim c = claims.fileClaim("POL", lossDate, new BigDecimal(amount), "test");
        claims.startReview(c.getClaimNumber());
        return c;
    }

    @Test
    void fullWorkflowOpenToPaid() {
        Claim c = reviewed("42000");
        assertEquals(new BigDecimal("37000"), claims.approve(c.getClaimNumber()));
        claims.pay(c.getClaimNumber());
        assertEquals(ClaimStatus.PAID, c.getStatus());
        assertEquals(4, c.getHistory().size());
    }

    @Test
    void claimBelowDeductibleIsRejected() {
        Claim c = reviewed("3000");
        assertEquals(BigDecimal.ZERO, claims.approve(c.getClaimNumber()));
        assertEquals(ClaimStatus.REJECTED, c.getStatus());
    }

    @Test
    void payoutIsCappedAtCoverageLimit() {
        Claim c = reviewed("900000");
        assertEquals(new BigDecimal("500000"), claims.approve(c.getClaimNumber()));
    }

    @Test
    void secondClaimOnlyGetsRemainingLimit() {
        Claim first = reviewed("405000");
        claims.approve(first.getClaimNumber());              // pays 4,00,000
        Claim second = reviewed("205000");
        assertEquals(new BigDecimal("100000"), claims.approve(second.getClaimNumber()));
    }

    @Test
    void lossBeforePolicyStartIsAutoRejected() {
        Claim c = claims.fileClaim("POL", TestData.START.minusDays(1), new BigDecimal("10000"), "old damage");
        assertEquals(ClaimStatus.REJECTED, c.getStatus());
    }

    @Test
    void claimOnCancelledPolicyIsAutoRejected() {
        policies.cancel("POL");
        Claim c = claims.fileClaim("POL", lossDate, new BigDecimal("10000"), "after cancel");
        assertEquals(ClaimStatus.REJECTED, c.getStatus());
    }

    @Test
    void cannotApproveWithoutReview() {
        Claim c = claims.fileClaim("POL", lossDate, new BigDecimal("10000"), "skip review");
        assertThrows(InvalidStateException.class, () -> claims.approve(c.getClaimNumber()));
    }

    @Test
    void cannotPayARejectedClaim() {
        Claim c = reviewed("20000");
        claims.reject(c.getClaimNumber(), "fraud suspected");
        assertThrows(InvalidStateException.class, () -> claims.pay(c.getClaimNumber()));
    }

    @Test
    void invalidInputsAreRejected() {
        assertThrows(ValidationException.class,
                () -> claims.fileClaim("POL", lossDate, new BigDecimal("-1"), "negative"));
        assertThrows(ValidationException.class,
                () -> claims.fileClaim("POL", LocalDate.now().plusDays(1), new BigDecimal("10"), "future"));
        assertThrows(NotFoundException.class,
                () -> claims.fileClaim("NOPE", lossDate, new BigDecimal("10"), "missing"));
    }
}
