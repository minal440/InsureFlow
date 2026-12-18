package com.insureflow.model;

import com.insureflow.exception.ValidationException;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/** A policyholder. Immutable: once created, its data cannot change. */
public final class Customer {
    private final String id;
    private final String name;
    private final LocalDate dateOfBirth;

    public Customer(String id, String name, LocalDate dateOfBirth) {
        if (id == null || id.isBlank()) throw new ValidationException("Customer id is required");
        if (name == null || name.isBlank()) throw new ValidationException("Customer name is required");
        if (dateOfBirth == null || dateOfBirth.isAfter(LocalDate.now())) {
            throw new ValidationException("Valid date of birth is required");
        }
        this.id = id;
        this.name = name;
        this.dateOfBirth = dateOfBirth;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }

    public int ageOn(LocalDate date) {
        return Period.between(dateOfBirth, date).getYears();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Customer c && id.equals(c.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "Customer[" + id + ", " + name + "]"; }
}
