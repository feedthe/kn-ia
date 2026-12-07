package com.example.investmentapproval.exception;

/** A request that is well-formed but violates a business validation rule (e.g. cost center not in category). */
public class InvalidRequestException extends RuntimeException {

    private final String field;

    public InvalidRequestException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
