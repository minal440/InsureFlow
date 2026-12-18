package com.insureflow.exception;

/** Base class for all business-rule errors in InsureFlow. */
public class InsureFlowException extends RuntimeException {
    public InsureFlowException(String message) {
        super(message);
    }
}
