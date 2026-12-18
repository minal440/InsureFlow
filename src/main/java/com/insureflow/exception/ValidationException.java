package com.insureflow.exception;

/** Thrown when input data breaks a business rule (e.g. negative amount). */
public class ValidationException extends InsureFlowException {
    public ValidationException(String message) {
        super(message);
    }
}
