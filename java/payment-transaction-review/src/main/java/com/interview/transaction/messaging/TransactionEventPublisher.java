package com.interview.transaction.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.transaction.domain.OutboxEvent;
import com.interview.transaction.domain.Transaction;
import com.interview.transaction.repository.OutboxEventRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Writes events to the outbox table inside the caller's transaction. The database write and the
 * event can no longer disagree: either both commit or neither does. The relay publishes later.
 */
@Component
public class TransactionEventPublisher {

  public record TransactionEvent(UUID eventId, String type, int version, Instant occurredAt,
      Long transactionId, String merchantId, String reference, BigDecimal amount,
      String currency) {
  }

  private final OutboxEventRepository outboxRepository;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public TransactionEventPublisher(OutboxEventRepository outboxRepository,
      ObjectMapper objectMapper, Clock clock) {
    this.outboxRepository = outboxRepository;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  public void publish(String type, Transaction transaction, BigDecimal amount) {
    // A typed event with an id and a version, serialised by Jackson. No card data, ever.
    TransactionEvent event = new TransactionEvent(UUID.randomUUID(), type, 1, Instant.now(clock),
        transaction.getId(), transaction.getMerchantId(), transaction.getReference(), amount,
        transaction.getCurrency());
    try {
      String payload = objectMapper.writeValueAsString(event);
      outboxRepository.save(new OutboxEvent(event.eventId().toString(), type,
          transaction.getId(), payload, event.occurredAt()));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not serialise event " + type, e);
    }
  }
}
