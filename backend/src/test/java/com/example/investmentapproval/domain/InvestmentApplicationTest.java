package com.example.investmentapproval.domain;

import com.example.investmentapproval.exception.DecisionConflictException;
import com.example.investmentapproval.exception.SelfDecisionException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static com.example.investmentapproval.domain.DecisionType.APPROVE;
import static com.example.investmentapproval.domain.DecisionType.REJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The approval state machine, tested without Spring or a database. */
class InvestmentApplicationTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);
    private static final Instant T2 = T0.plusSeconds(120);

    @Test
    void newApplicationIsPendingAndDerivesRequiredApprovalsFromAmount() {
        InvestmentApplication application = applicationOf("2500.00");

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(application.getRequiredApprovals()).isEqualTo(3);
        assertThat(application.approvalCount()).isZero();
        assertThat(application.getFinalizedAt()).isNull();
    }

    @Test
    void staysPendingUntilTheLastRequiredApproval() {
        InvestmentApplication application = applicationOf("1500");

        application.recordDecision("carol", APPROVE, null, T1);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(application.approvalCount()).isEqualTo(1);

        application.recordDecision("dave", APPROVE, "ok", T2);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(application.getFinalizedAt()).isEqualTo(T2);
    }

    @Test
    void singleRejectionRejectsEvenAfterEarlierApprovals() {
        InvestmentApplication application = applicationOf("3000");
        application.recordDecision("carol", APPROVE, null, T1);
        application.recordDecision("dave", APPROVE, null, T1);

        application.recordDecision("erin", REJECT, "Budget frozen", T2);

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(application.getFinalizedAt()).isEqualTo(T2);
        assertThat(application.getDecisions())
                .extracting(Decision::getApprover, Decision::getType)
                .containsExactly(
                        tuple("carol", APPROVE),
                        tuple("dave", APPROVE),
                        tuple("erin", REJECT));
    }

    @Test
    void requesterCannotDecideOnOwnApplication() {
        InvestmentApplication application = applicationOf("500");

        assertThat(application.canBeDecidedBy("alice")).isFalse();
        assertThatThrownBy(() -> application.recordDecision("alice", APPROVE, null, T1))
                .isInstanceOf(SelfDecisionException.class);
        assertThat(application.getDecisions()).isEmpty();
    }

    @Test
    void approverCannotDecideTwice() {
        InvestmentApplication application = applicationOf("1500");
        application.recordDecision("carol", APPROVE, null, T1);

        assertThat(application.canBeDecidedBy("carol")).isFalse();
        assertThatThrownBy(() -> application.recordDecision("carol", APPROVE, null, T2))
                .isInstanceOf(DecisionConflictException.class)
                .hasMessageContaining("already decided");
        assertThat(application.approvalCount()).isEqualTo(1);
    }

    @Test
    void noDecisionsAcceptedOnceFinal() {
        InvestmentApplication approved = applicationOf("800");
        approved.recordDecision("carol", APPROVE, null, T1);

        assertThat(approved.canBeDecidedBy("dave")).isFalse();
        assertThatThrownBy(() -> approved.recordDecision("dave", REJECT, null, T2))
                .isInstanceOf(DecisionConflictException.class)
                .hasMessageContaining("APPROVED");
        assertThat(approved.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
    }

    private static InvestmentApplication applicationOf(String amount) {
        // The cost center is irrelevant to the approval rules.
        return new InvestmentApplication("New laptops", "Replacement cycle", new BigDecimal(amount), "EUR",
                null, "alice", T0);
    }
}
