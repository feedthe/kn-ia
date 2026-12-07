package com.example.investmentapproval.repository;

import com.example.investmentapproval.domain.ApplicationStatus;
import com.example.investmentapproval.domain.InvestmentApplication;
import org.springframework.data.jpa.domain.Specification;

/** Composable query filters for listing IAs. */
public final class InvestmentApplicationSpecifications {

    private InvestmentApplicationSpecifications() {
    }

    public static Specification<InvestmentApplication> any() {
        return (root, query, cb) -> cb.conjunction();
    }

    public static Specification<InvestmentApplication> hasStatus(ApplicationStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<InvestmentApplication> requestedBy(String username) {
        return (root, query, cb) -> cb.equal(root.get("requester"), username);
    }
}
