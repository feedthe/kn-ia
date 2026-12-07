package com.example.investmentapproval.dto;

import com.example.investmentapproval.domain.ApplicationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * One IA with its full decision history.
 *
 * @param canDecide true if the current user may approve or reject this IA now
 */
public record ApplicationDetailResponse(
        Long id,
        String title,
        String description,
        BigDecimal amount,
        String currency,
        ReferenceResponse category,
        ReferenceResponse costCenter,
        String requester,
        ApplicationStatus status,
        int requiredApprovals,
        int approvalCount,
        Instant createdAt,
        Instant finalizedAt,
        boolean canDecide,
        List<DecisionResponse> decisions) {
}
