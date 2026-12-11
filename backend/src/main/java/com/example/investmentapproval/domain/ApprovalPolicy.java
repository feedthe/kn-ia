package com.example.investmentapproval.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The business rule that maps an amount to the number of approvals it needs:
 * one approver for every started 1,000, i.e. {@code ceil(amount / 1000)}.
 */
public final class ApprovalPolicy {

    static final BigDecimal APPROVAL_STEP = BigDecimal.valueOf(1_000);

    private ApprovalPolicy() {
    }

    public static int requiredApprovals(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        // Request validation caps the amount so the result always fits an int. If a caller skips
        // that validation, intValueExact fails loudly instead of overflowing silently.
        return amount.divide(APPROVAL_STEP, 0, RoundingMode.CEILING).intValueExact();
    }
}
