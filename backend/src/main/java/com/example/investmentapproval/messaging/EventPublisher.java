package com.example.investmentapproval.messaging;

import com.example.investmentapproval.domain.OutboxEvent;

/**
 * Sends one integration event to the outside world. This is the only class that knows the
 * transport. To move to RabbitMQ or Kafka, add an implementation (e.g. with RabbitTemplate or
 * KafkaTemplate) and nothing else changes.
 *
 * <p>Implementations should throw if delivery fails, so the relay keeps the event and retries it later.
 */
public interface EventPublisher {

    void publish(OutboxEvent event);
}
