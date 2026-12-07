package com.example.investmentapproval.messaging;

import com.example.investmentapproval.domain.InvestmentApplication;
import com.example.investmentapproval.domain.OutboxEvent;
import com.example.investmentapproval.repository.OutboxEventRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.UUID;

/** Stores integration events in the outbox table, inside the caller's transaction. */
@Component
public class OutboxWriter {

    private final OutboxEventRepository repository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public OutboxWriter(OutboxEventRepository repository, JsonMapper jsonMapper, Clock clock) {
        this.repository = repository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    /** MANDATORY: the event must commit or roll back together with the status change. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void applicationFinalized(InvestmentApplication application) {
        UUID eventId = UUID.randomUUID();
        String eventType = ApplicationFinalizedEvent.typeFor(application.getStatus());
        var event = new ApplicationFinalizedEvent(
                eventId,
                eventType,
                application.getId(),
                application.getTitle(),
                application.getRequester(),
                application.getStatus(),
                application.getAmount(),
                application.getCurrency(),
                application.getCategory().getCode(),
                application.getCostCenter().getCode(),
                application.getFinalizedAt());

        repository.save(new OutboxEvent(eventId, eventType, application.getId(),
                jsonMapper.writeValueAsString(event), clock.instant()));
    }
}
