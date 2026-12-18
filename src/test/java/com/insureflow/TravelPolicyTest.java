package com.insureflow;

import com.insureflow.exception.ValidationException;
import com.insureflow.model.Customer;
import com.insureflow.model.Policy;
import com.insureflow.model.PolicyType;
import com.insureflow.model.TravelPolicy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TravelPolicyTest {

    private TravelPolicy trip(int travellerAge, int tripDays) {
        Customer c = TestData.customer("T" + travellerAge, travellerAge);
        return new TravelPolicy("TRV-" + travellerAge, c, TestData.START, 12,
                new BigDecimal("500000"), new BigDecimal("2000"),
                new BigDecimal("100000"), tripDays);
    }

    @Test
    void normalTripCostsTwoPercent() {
        assertEquals(new BigDecimal("2000.00"), trip(30, 10).calculatePremium());
    }

    @Test
    void seniorTravellerPaysFiftyPercentMore() {
        assertEquals(new BigDecimal("3000.00"), trip(65, 10).calculatePremium());
    }

    @Test
    void tripLongerThan180DaysIsRejected() {
        assertThrows(ValidationException.class, () -> trip(30, 181));
    }

    @Test
    void travelIsItsOwnPolicyType() {
        Policy p = trip(30, 10);
        assertEquals(PolicyType.TRAVEL, p.getType());
    }
}