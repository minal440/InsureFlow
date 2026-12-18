package com.insureflow;

import com.insureflow.model.AutoPolicy;
import com.insureflow.model.Customer;
import com.insureflow.model.HomePolicy;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Shared test fixtures. */
public final class TestData {
    private TestData() {}

    public static final LocalDate START = LocalDate.now().minusMonths(3);

    public static Customer customer(String id, int age) {
        return new Customer(id, "Customer " + id, START.minusYears(age).minusDays(1));
    }

    /** Vehicle 8,00,000 -> premium 24,000 for a 30-year-old driver. Limit 5 L, deductible 5,000. */
    public static AutoPolicy auto(String number, int driverAge) {
        return new AutoPolicy(number, customer("C-" + number, driverAge), START, 12,
                new BigDecimal("500000"), new BigDecimal("5000"), new BigDecimal("800000"));
    }

    public static HomePolicy home(String number, int buildingAge, boolean flood) {
        return new HomePolicy(number, customer("C-" + number, 45), START, 12,
                new BigDecimal("4000000"), new BigDecimal("25000"),
                new BigDecimal("6000000"), buildingAge, flood);
    }
}
