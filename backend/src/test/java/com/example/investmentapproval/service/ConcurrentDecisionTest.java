package com.example.investmentapproval.service;

import com.example.investmentapproval.domain.ApplicationStatus;
import com.example.investmentapproval.domain.DecisionType;
import com.example.investmentapproval.dto.CreateApplicationRequest;
import com.example.investmentapproval.dto.DecisionRequest;
import com.example.investmentapproval.exception.DecisionConflictException;
import com.example.investmentapproval.security.CurrentUser;
import com.example.investmentapproval.security.Roles;
import com.example.investmentapproval.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Several approvers decide at the same moment. The row lock must serialize them: the IA is
 * finalized exactly once, later decisions are refused, and exactly one event goes to the outbox.
 */
class ConcurrentDecisionTest extends IntegrationTest {

    @Autowired
    InvestmentApplicationService service;

    @Test
    void concurrentApprovalsFinalizeExactlyOnce() throws Exception {
        long id = service.create(
                new CreateApplicationRequest("Forklift", "Warehouse", new BigDecimal("1500"), "EUR", "FACILITIES", "FC-200"),
                new CurrentUser("alice", Set.of(Roles.REQUESTER))).id(); // needs 2 approvals

        List<String> approvers = List.of("carol", "dave", "erin");
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ApplicationStatus>> results;
        try (ExecutorService pool = Executors.newFixedThreadPool(approvers.size())) {
            results = approvers.stream()
                    .map(approver -> pool.submit((Callable<ApplicationStatus>) () -> {
                        start.await();
                        return service.decide(id, new DecisionRequest(DecisionType.APPROVE, null),
                                new CurrentUser(approver, Set.of(Roles.APPROVER))).status();
                    }))
                    .toList();
            start.countDown();
        }

        int succeeded = 0;
        int conflicted = 0;
        for (Future<ApplicationStatus> result : results) {
            try {
                result.get();
                succeeded++;
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(DecisionConflictException.class);
                conflicted++;
            }
        }

        assertThat(succeeded).isEqualTo(2);
        assertThat(conflicted).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from decision where application_id = ?", Long.class, id))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("select status from investment_application where id = ?", String.class, id))
                .isEqualTo("APPROVED");
        assertThat(jdbc.queryForObject("select count(*) from outbox_event where aggregate_id = ?", Long.class, id))
                .isEqualTo(1);
    }
}
