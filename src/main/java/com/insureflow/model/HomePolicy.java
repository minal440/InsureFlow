package com.insureflow.model;

import com.insureflow.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Home insurance. Price depends on property value, age and flood risk. */
public class HomePolicy extends Policy {
    private static final BigDecimal BASE_RATE = new BigDecimal("0.005"); // 0.5% of property value
    private final BigDecimal propertyValue;
    private final int buildingAgeYears;
    private final boolean floodZone;

    public HomePolicy(String policyNumber, Customer holder, LocalDate startDate, int termMonths,
                      BigDecimal coverageLimit, BigDecimal deductible,
                      BigDecimal propertyValue, int buildingAgeYears, boolean floodZone) {
        super(policyNumber, holder, startDate, termMonths, coverageLimit, deductible);
        if (propertyValue.signum() <= 0) throw new ValidationException("Property value must be positive");
        if (buildingAgeYears < 0) throw new ValidationException("Building age cannot be negative");
        this.propertyValue = propertyValue;
        this.buildingAgeYears = buildingAgeYears;
        this.floodZone = floodZone;
    }

    @Override
    protected BigDecimal basePremium() {
        return propertyValue.multiply(BASE_RATE);
    }

    /** Older buildings and flood zones cost more. */
    @Override
    protected BigDecimal riskFactor() {
        BigDecimal factor = BigDecimal.ONE;
        if (buildingAgeYears > 30) factor = factor.add(new BigDecimal("0.20"));
        if (floodZone) factor = factor.add(new BigDecimal("0.40"));
        return factor;
    }

    @Override
    public PolicyType getType() { return PolicyType.HOME; }

    public BigDecimal getPropertyValue() { return propertyValue; }
    public int getBuildingAgeYears() { return buildingAgeYears; }
    public boolean isFloodZone() { return floodZone; }
}
