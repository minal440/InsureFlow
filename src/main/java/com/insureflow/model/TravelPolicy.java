package com.insureflow.model;

import com.insureflow.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Travel insurance. Price depends on trip cost and the traveller's age. */
public class TravelPolicy extends Policy {
    private static final BigDecimal BASE_RATE = new BigDecimal("0.02"); // 2% of trip cost
    private static final int MAX_TRIP_DAYS = 180;

    private final BigDecimal tripCost;
    private final int tripDays;
    private final int travellerAge;

    public TravelPolicy(String policyNumber, Customer holder, LocalDate startDate, int termMonths,
                        BigDecimal coverageLimit, BigDecimal deductible,
                        BigDecimal tripCost, int tripDays) {
        super(policyNumber, holder, startDate, termMonths, coverageLimit, deductible);
        if (tripCost.signum() <= 0) throw new ValidationException("Trip cost must be positive");
        if (tripDays < 1 || tripDays > MAX_TRIP_DAYS)
            throw new ValidationException("Trip must be 1 to " + MAX_TRIP_DAYS + " days");
        this.tripCost = tripCost;
        this.tripDays = tripDays;
        this.travellerAge = holder.ageOn(startDate);
    }

    @Override
    protected BigDecimal basePremium() {
        return tripCost.multiply(BASE_RATE);
    }

    /** Travellers aged 60+ carry higher medical risk abroad. */
    @Override
    protected BigDecimal riskFactor() {
        if (travellerAge >= 60) return new BigDecimal("1.50");
        return BigDecimal.ONE;
    }

    @Override
    public PolicyType getType() { return PolicyType.TRAVEL; }

    public BigDecimal getTripCost() { return tripCost; }
    public int getTripDays() { return tripDays; }
}