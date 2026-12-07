package com.example.investmentapproval.messaging;

import com.example.investmentapproval.domain.OutboxEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * In-process implementation: writes the event as a structured log entry. A log shipper or a
 * test can pick it up, and it shows where a real broker would plug in.
 */
@Component
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(OutboxEvent event) {
        log.atInfo()
                .addKeyValue("eventId", event.getId())
                .addKeyValue("eventType", event.getEventType())
                .addKeyValue("applicationId", event.getAggregateId())
                .addKeyValue("payload", event.getPayload())
                .log("Integration event published: {}", event.getEventType());
    }
}
