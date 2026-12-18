package com.insureflow.model;

import com.insureflow.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Car insurance. Price depends on vehicle value and the driver's age. */
public class AutoPolicy extends Policy {
    private static final BigDecimal BASE_RATE = new BigDecimal("0.03"); // 3% of vehicle value
    private final BigDecimal vehicleValue;
    private final int driverAge;

    public AutoPolicy(String policyNumber, Customer holder, LocalDate startDate, int termMonths,
                      BigDecimal coverageLimit, BigDecimal deductible, BigDecimal vehicleValue) {
        super(policyNumber, holder, startDate, termMonths, coverageLimit, deductible);
        if (vehicleValue.signum() <= 0) throw new ValidationException("Vehicle value must be positive");
        this.driverAge = holder.ageOn(startDate);
        if (driverAge < 18) throw new ValidationException("Driver must be at least 18");
        this.vehicleValue = vehicleValue;
    }

    @Override
    protected BigDecimal basePremium() {
        return vehicleValue.multiply(BASE_RATE);
    }

    /** Young and senior drivers are higher risk. */
    @Override
    protected BigDecimal riskFactor() {
        if (driverAge < 25) return new BigDecimal("1.50");
        if (driverAge >= 70) return new BigDecimal("1.30");
        return BigDecimal.ONE;
    }

    @Override
    public PolicyType getType() { return PolicyType.AUTO; }

    public BigDecimal getVehicleValue() { return vehicleValue; }
}
