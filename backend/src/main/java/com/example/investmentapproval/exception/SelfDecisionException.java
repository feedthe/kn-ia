package com.example.investmentapproval.exception;

/** Segregation of duties: a requester may not approve or reject their own IA, even if they hold the approver role. */
public class SelfDecisionException extends RuntimeException {

    public SelfDecisionException() {
        super("Requesters cannot decide on their own investment application");
    }
}
