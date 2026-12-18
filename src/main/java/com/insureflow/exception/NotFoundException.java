package com.insureflow.exception;

/** Thrown when a policy, claim or invoice id does not exist. */
public class NotFoundException extends InsureFlowException {
    public NotFoundException(String message) {
        super(message);
    }
}
