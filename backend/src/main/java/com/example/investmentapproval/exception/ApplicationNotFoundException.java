package com.example.investmentapproval.exception;

/** The IA does not exist, or the current user is not allowed to see it (we do not reveal which). */
public class ApplicationNotFoundException extends RuntimeException {

    public ApplicationNotFoundException(long id) {
        super("Investment application " + id + " not found");
    }
}
