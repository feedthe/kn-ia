package com.example.investmentapproval.messaging;

import com.example.investmentapproval.domain.ApplicationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Integration event payload: an IA reached a final status. This is a public contract for other
 * systems (e.g. a notification service), so it carries what they need and no JPA internals.
 */
public record ApplicationFinalizedEvent(
        UUID eventId,
        String eventType,
        Long applicationId,
        String title,
        String requester,
        ApplicationStatus status,
        BigDecimal amount,
        String currency,
        String categoryCode,
        String costCenterCode,
        Instant finalizedAt) {

    public static final String APPROVED = "investment-application.approved";
    public static final String REJECTED = "investment-application.rejected";

    public static String typeFor(ApplicationStatus status) {
        return switch (status) {
            case APPROVED -> APPROVED;
            case REJECTED -> REJECTED;
            case PENDING -> throw new IllegalArgumentException("PENDING is not a final status");
        };
    }
}
