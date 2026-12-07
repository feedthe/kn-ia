package com.example.investmentapproval.support;

import com.example.investmentapproval.domain.OutboxEvent;
import com.example.investmentapproval.messaging.EventPublisher;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Test double for the message broker: records what was published and can simulate outages. */
public class RecordingEventPublisher implements EventPublisher {

    private final List<OutboxEvent> published = new CopyOnWriteArrayList<>();
    private final AtomicInteger failuresToSimulate = new AtomicInteger();

    @Override
    public void publish(OutboxEvent event) {
        if (failuresToSimulate.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("Simulated broker outage");
        }
        published.add(event);
    }

    public void failNext(int times) {
        failuresToSimulate.set(times);
    }

    public List<OutboxEvent> published() {
        return List.copyOf(published);
    }

    public void reset() {
        published.clear();
        failuresToSimulate.set(0);
    }
}
