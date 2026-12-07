package com.example.investmentapproval.dto;

import com.example.investmentapproval.domain.ApplicationStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One row in the IA list.
 *
 * @param canDecide true if the current user may approve or reject this IA now
 */
public record ApplicationSummaryResponse(
        Long id,
        String title,
        BigDecimal amount,
        String currency,
        ReferenceResponse category,
        String requester,
        ApplicationStatus status,
        int requiredApprovals,
        int approvalCount,
        Instant createdAt,
        Instant finalizedAt,
        boolean canDecide) {
}
