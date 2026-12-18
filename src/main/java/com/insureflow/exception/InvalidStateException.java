package com.insureflow.exception;

/** Thrown when an action is not allowed in the object's current status. */
public class InvalidStateException extends InsureFlowException {
    public InvalidStateException(String message) {
        super(message);
    }
}
