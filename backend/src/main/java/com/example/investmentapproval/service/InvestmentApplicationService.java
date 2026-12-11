package com.example.investmentapproval.service;

import com.example.investmentapproval.config.AppProperties;
import com.example.investmentapproval.domain.ApplicationStatus;
import com.example.investmentapproval.domain.CostCenter;
import com.example.investmentapproval.domain.InvestmentApplication;
import com.example.investmentapproval.dto.ApplicationDetailResponse;
import com.example.investmentapproval.dto.ApplicationMapper;
import com.example.investmentapproval.dto.ApplicationSummaryResponse;
import com.example.investmentapproval.dto.CreateApplicationRequest;
import com.example.investmentapproval.dto.DecisionRequest;
import com.example.investmentapproval.dto.PageResponse;
import com.example.investmentapproval.exception.ApplicationNotFoundException;
import com.example.investmentapproval.exception.InvalidRequestException;
import com.example.investmentapproval.messaging.OutboxWriter;
import com.example.investmentapproval.repository.CostCenterRepository;
import com.example.investmentapproval.repository.InvestmentApplicationRepository;
import com.example.investmentapproval.security.CurrentUser;
import io.micrometer.core.instrument.MeterRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;

import static com.example.investmentapproval.repository.InvestmentApplicationSpecifications.any;
import static com.example.investmentapproval.repository.InvestmentApplicationSpecifications.hasStatus;
import static com.example.investmentapproval.repository.InvestmentApplicationSpecifications.requestedBy;

/**
 * Use cases for Investment Applications. This class handles transactions, visibility rules,
 * reference-data checks and side effects (outbox, metrics, logs). The approval rules themselves
 * are in {@link InvestmentApplication}.
 *
 * <p>Visibility: approvers see every IA. Everyone else sees only the IAs they requested. An IA
 * the user may not see is reported as "not found", so its existence is not revealed.
 */
@Service
@Transactional(readOnly = true)
public class InvestmentApplicationService {

    private static final Logger log = LoggerFactory.getLogger(InvestmentApplicationService.class);
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final InvestmentApplicationRepository applications;
    private final CostCenterRepository costCenters;
    private final OutboxWriter outbox;
    private final AppProperties properties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public InvestmentApplicationService(InvestmentApplicationRepository applications,
                                        CostCenterRepository costCenters,
                                        OutboxWriter outbox,
                                        AppProperties properties,
                                        MeterRegistry meterRegistry,
                                        Clock clock) {
        this.applications = applications;
        this.costCenters = costCenters;
        this.outbox = outbox;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Transactional
    public ApplicationDetailResponse create(CreateApplicationRequest request, CurrentUser user) {
        // Rules that need configuration or the database are checked here; the shape of the input
        // was already checked by Bean Validation on the request record.
        if (!properties.supportedCurrencies().contains(request.currency())) {
            throw new InvalidRequestException("currency", "Currency " + request.currency() + " is not supported");
        }
        CostCenter costCenter = costCenters.findByCode(request.costCenterCode())
                .orElseThrow(() -> new InvalidRequestException("costCenterCode",
                        "Unknown cost center " + request.costCenterCode()));
        if (!costCenter.belongsTo(request.categoryCode())) {
            throw new InvalidRequestException("costCenterCode",
                    "Cost center " + costCenter.getCode() + " does not belong to category " + request.categoryCode());
        }

        InvestmentApplication application = applications.save(new InvestmentApplication(
                request.title().strip(),
                request.description().strip(),
                request.amount(),
                request.currency(),
                costCenter,
                user.username(),
                clock.instant()));

        afterCommit(() -> {
            meterRegistry.counter("investment_applications.submitted").increment();
            log.atInfo()
                    .addKeyValue("applicationId", application.getId())
                    .addKeyValue("requester", user.username())
                    .addKeyValue("requiredApprovals", application.getRequiredApprovals())
                    .log("Investment application created");
        });
        return ApplicationMapper.toDetail(application, user);
    }

    public ApplicationDetailResponse get(long id, CurrentUser user) {
        InvestmentApplication application = applications.findById(id)
                .filter(found -> isVisibleTo(found, user))
                .orElseThrow(() -> new ApplicationNotFoundException(id));
        return ApplicationMapper.toDetail(application, user);
    }

    public PageResponse<ApplicationSummaryResponse> list(@Nullable ApplicationStatus status, int page, int size,
                                                         CurrentUser user) {
        // Optional filters are combined as Specifications: one query method instead of one
        // derived method per combination (all, by status, by requester, by both).
        Specification<InvestmentApplication> filter = any();
        if (status != null) {
            filter = filter.and(hasStatus(status));
        }
        if (!user.isApprover()) {
            filter = filter.and(requestedBy(user.username()));
        }
        var result = applications.findAll(filter, PageRequest.of(page, size, NEWEST_FIRST))
                .map(application -> ApplicationMapper.toSummary(application, user));
        return PageResponse.from(result);
    }

    /**
     * Records an approval or rejection. The IA row is locked for the rest of the transaction, so
     * concurrent decisions on the same IA run one after the other and see each other's results.
     */
    @Transactional
    public ApplicationDetailResponse decide(long id, DecisionRequest request, CurrentUser user) {
        // No visibility check here: only approvers reach this method, and approvers see every IA.
        InvestmentApplication application = applications.findByIdForUpdate(id)
                .orElseThrow(() -> new ApplicationNotFoundException(id));

        application.recordDecision(user.username(), request.decision(), normalize(request.comment()), clock.instant());

        ApplicationStatus status = application.getStatus();
        if (status.isFinal()) {
            outbox.applicationFinalized(application);
        }

        afterCommit(() -> {
            meterRegistry.counter("investment_applications.decisions", "decision", request.decision().name()).increment();
            if (status.isFinal()) {
                meterRegistry.counter("investment_applications.finalized", "status", status.name()).increment();
            }
            log.atInfo()
                    .addKeyValue("applicationId", id)
                    .addKeyValue("approver", user.username())
                    .addKeyValue("decision", request.decision())
                    .addKeyValue("status", status)
                    .log("Decision recorded");
        });
        return ApplicationMapper.toDetail(application, user);
    }

    /**
     * Runs metrics and logs only after the transaction has committed, so they never report a
     * change that was rolled back.
     */
    private static void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private static boolean isVisibleTo(InvestmentApplication application, CurrentUser user) {
        return user.isApprover() || application.isRequestedBy(user.username());
    }

    private static @Nullable String normalize(@Nullable String comment) {
        return comment == null || comment.isBlank() ? null : comment.strip();
    }
}
