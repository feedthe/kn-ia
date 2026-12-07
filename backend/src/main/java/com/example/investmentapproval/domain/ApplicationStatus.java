package com.example.investmentapproval.domain;

public enum ApplicationStatus {
    PENDING,
    APPROVED,
    REJECTED;

    public boolean isFinal() {
        return this != PENDING;
    }
}
