package com.example.investmentapproval.exception;

/** A decision that conflicts with the current state: the IA is already final, or the approver already decided. */
public class DecisionConflictException extends RuntimeException {

    public DecisionConflictException(String message) {
        super(message);
    }
}
