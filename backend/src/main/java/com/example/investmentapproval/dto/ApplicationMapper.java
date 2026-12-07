package com.example.investmentapproval.dto;

import com.example.investmentapproval.domain.Category;
import com.example.investmentapproval.domain.CostCenter;
import com.example.investmentapproval.domain.Decision;
import com.example.investmentapproval.domain.InvestmentApplication;
import com.example.investmentapproval.security.CurrentUser;

/**
 * Entity to DTO mapping. Call it inside a transaction: it reads lazy associations.
 * It is hand-written because it is small, and that keeps it easy to read and to debug.
 */
public final class ApplicationMapper {

    private ApplicationMapper() {
    }

    public static ApplicationSummaryResponse toSummary(InvestmentApplication application, CurrentUser user) {
        return new ApplicationSummaryResponse(
                application.getId(),
                application.getTitle(),
                application.getAmount(),
                application.getCurrency(),
                toReference(application.getCategory()),
                application.getRequester(),
                application.getStatus(),
                application.getRequiredApprovals(),
                application.approvalCount(),
                application.getCreatedAt(),
                application.getFinalizedAt(),
                canDecide(application, user));
    }

    public static ApplicationDetailResponse toDetail(InvestmentApplication application, CurrentUser user) {
        return new ApplicationDetailResponse(
                application.getId(),
                application.getTitle(),
                application.getDescription(),
                application.getAmount(),
                application.getCurrency(),
                toReference(application.getCategory()),
                toReference(application.getCostCenter()),
                application.getRequester(),
                application.getStatus(),
                application.getRequiredApprovals(),
                application.approvalCount(),
                application.getCreatedAt(),
                application.getFinalizedAt(),
                canDecide(application, user),
                application.getDecisions().stream().map(ApplicationMapper::toDecision).toList());
    }

    private static boolean canDecide(InvestmentApplication application, CurrentUser user) {
        return user.isApprover() && application.canBeDecidedBy(user.username());
    }

    private static DecisionResponse toDecision(Decision decision) {
        return new DecisionResponse(decision.getApprover(), decision.getType(), decision.getComment(),
                decision.getDecidedAt());
    }

    private static ReferenceResponse toReference(Category category) {
        return new ReferenceResponse(category.getId(), category.getName());
    }

    private static ReferenceResponse toReference(CostCenter costCenter) {
        return new ReferenceResponse(costCenter.getId(), costCenter.getCode() + " - " + costCenter.getName());
    }
}
