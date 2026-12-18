package com.insureflow.model;

import com.insureflow.exception.InvalidStateException;
import com.insureflow.exception.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One premium instalment for a policy, as in Guidewire BillingCenter (simplified). */
public class Invoice {
    public enum Status { DUE, PAID, CANCELLED }

    private final String invoiceNumber;
    private final String policyNumber;
    private final int installmentNo;
    private final BigDecimal amount;
    private final LocalDate dueDate;
    private Status status = Status.DUE;

    public Invoice(String invoiceNumber, String policyNumber, int installmentNo,
                   BigDecimal amount, LocalDate dueDate) {
        if (amount.signum() <= 0) throw new ValidationException("Invoice amount must be positive");
        this.invoiceNumber = invoiceNumber;
        this.policyNumber = policyNumber;
        this.installmentNo = installmentNo;
        this.amount = amount;
        this.dueDate = dueDate;
    }

    public void pay(BigDecimal payment) {
        if (status != Status.DUE) throw new InvalidStateException("Invoice " + invoiceNumber + " is " + status);
        if (payment.compareTo(amount) != 0) {
            throw new ValidationException("Payment must equal the invoice amount " + amount);
        }
        status = Status.PAID;
    }

    public void cancel() {
        if (status == Status.DUE) status = Status.CANCELLED;
    }

    public boolean isOverdue(LocalDate today) {
        return status == Status.DUE && today.isAfter(dueDate);
    }

    public String getInvoiceNumber() { return invoiceNumber; }
    public String getPolicyNumber() { return policyNumber; }
    public int getInstallmentNo() { return installmentNo; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getDueDate() { return dueDate; }
    public Status getStatus() { return status; }
}
