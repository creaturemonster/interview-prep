package com.interview.transaction.messaging;

import com.interview.transaction.domain.OutboxEvent;
import com.interview.transaction.repository.OutboxEventRepository;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Publishes outbox rows to Kafka, keyed by transaction id so order holds per transaction. */
@Component
@ConditionalOnProperty(name = "app.outbox.relay.enabled", havingValue = "true",
    matchIfMissing = true)
public class OutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
  private static final String TOPIC = "transaction-events";

  private final OutboxEventRepository outboxRepository;
  private final KafkaTemplate<String, String> kafkaTemplate;

  public OutboxRelay(OutboxEventRepository outboxRepository,
      KafkaTemplate<String, String> kafkaTemplate) {
    this.outboxRepository = outboxRepository;
    this.kafkaTemplate = kafkaTemplate;
  }

  @Scheduled(fixedDelayString = "${app.outbox.relay.delay-ms:5000}")
  @Transactional
  public void relay() {
    for (OutboxEvent event : outboxRepository.findTop50ByPublishedFalseOrderByIdAsc()) {
      try {
        kafkaTemplate.send(TOPIC, String.valueOf(event.getTransactionId()), event.getPayload())
            .get(Duration.ofSeconds(2).toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        event.setPublished(true);
        outboxRepository.save(event);
      } catch (Exception e) {
        // Not swallowed: the row stays unpublished and is retried on the next pass.
        log.warn("Outbox event {} for transaction {} not published yet: {}",
            event.getEventId(), event.getTransactionId(), e.getMessage());
      }
    }
  }
}
