package com.example.investmentapproval.messaging;

import com.example.investmentapproval.config.AppProperties;
import com.example.investmentapproval.domain.OutboxEvent;
import com.example.investmentapproval.repository.OutboxEventRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Delivers outbox events to the {@link EventPublisher}, oldest first.
 *
 * <p>Delivery is at-least-once. If the process dies after publishing but before the commit, the
 * event is sent again, so consumers deduplicate by event id. If publishing fails, the relay stops
 * and tries the same events again on the next poll.
 *
 * <p>Known limits, accepted for this scope: ordering holds for one instance only (with several
 * instances, {@code SKIP LOCKED} lets a newer event overtake an older one), and an event that can
 * never be published blocks the queue, because there is no attempt counter or dead-letter handling.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final EventPublisher publisher;
    private final AppProperties properties;
    private final Clock clock;
    private final Counter publishedCounter;
    private final Counter failedCounter;

    public OutboxRelay(OutboxEventRepository repository, EventPublisher publisher, AppProperties properties,
                       Clock clock, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.publisher = publisher;
        this.properties = properties;
        this.clock = clock;
        this.publishedCounter = meterRegistry.counter("outbox.events.published");
        this.failedCounter = meterRegistry.counter("outbox.events.failed");
    }

    /** @return the number of events published in this run */
    @Scheduled(fixedDelayString = "${app.outbox.poll-interval:PT2S}")
    @Transactional
    public int publishPending() {
        List<OutboxEvent> batch = repository.lockUnpublishedBatch(properties.outbox().batchSize());
        int published = 0;
        for (OutboxEvent event : batch) {
            try {
                publisher.publish(event);
            } catch (RuntimeException e) {
                failedCounter.increment();
                log.atWarn()
                        .addKeyValue("eventId", event.getId())
                        .setCause(e)
                        .log("Publishing outbox event failed, will retry");
                break;
            }
            event.markPublished(clock.instant());
            publishedCounter.increment();
            published++;
        }
        return published;
    }
}
