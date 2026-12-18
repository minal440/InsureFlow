package com.insureflow;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.ValidationException;
import com.insureflow.model.AutoPolicy;
import com.insureflow.model.Customer;
import com.insureflow.model.Policy;
import com.insureflow.model.PolicyStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyTest {

    @Test
    void autoPremiumForStandardDriver() {
        assertEquals(new BigDecimal("24000.00"), TestData.auto("A1", 30).calculatePremium());
    }

    @Test
    void youngDriverPaysFiftyPercentMore() {
        assertEquals(new BigDecimal("36000.00"), TestData.auto("A2", 21).calculatePremium());
    }

    @Test
    void seniorDriverPaysThirtyPercentMore() {
        assertEquals(new BigDecimal("31200.00"), TestData.auto("A3", 72).calculatePremium());
    }

    @Test
    void homePremiumAddsAgeAndFloodLoadings() {
        assertEquals(new BigDecimal("30000.00"), TestData.home("H1", 10, false).calculatePremium());
        assertEquals(new BigDecimal("48000.00"), TestData.home("H2", 35, true).calculatePremium());
    }

    @Test
    void polymorphismLetsServicesPriceAnyPolicyType() {
        Policy[] policies = {TestData.auto("A4", 30), TestData.home("H3", 10, false)};
        BigDecimal total = BigDecimal.ZERO;
        for (Policy p : policies) total = total.add(p.calculatePremium());
        assertEquals(new BigDecimal("54000.00"), total);
    }

    @Test
    void underageDriverIsRejected() {
        assertThrows(ValidationException.class, () -> TestData.auto("A5", 17));
    }

    @Test
    void deductibleMustBeBelowCoverageLimit() {
        Customer c = TestData.customer("X", 30);
        assertThrows(ValidationException.class, () -> new AutoPolicy("A6", c, TestData.START, 12,
                new BigDecimal("1000"), new BigDecimal("1000"), new BigDecimal("50000")));
    }

    @Test
    void lifecycleQuotedToActiveToCancelled() {
        Policy p = TestData.auto("A7", 30);
        assertEquals(PolicyStatus.QUOTED, p.getStatus());
        p.activate();
        assertEquals(PolicyStatus.ACTIVE, p.getStatus());
        p.cancel();
        assertEquals(PolicyStatus.CANCELLED, p.getStatus());
    }

    @Test
    void cannotCancelAQuote() {
        assertThrows(InvalidStateException.class, () -> TestData.auto("A8", 30).cancel());
    }

    @Test
    void inForceOnlyInsideTermWhileActive() {
        Policy p = TestData.auto("A9", 30);
        assertFalse(p.isInForceOn(LocalDate.now()), "a quote is not in force");
        p.activate();
        assertTrue(p.isInForceOn(LocalDate.now()));
        assertFalse(p.isInForceOn(TestData.START.minusDays(1)));
        assertFalse(p.isInForceOn(p.getEndDate()));
    }

    @Test
    void policyExpiresAfterTermEnds() {
        Policy p = TestData.auto("A10", 30);
        p.activate();
        p.expireIfEnded(p.getEndDate());
        assertEquals(PolicyStatus.EXPIRED, p.getStatus());
    }
}
