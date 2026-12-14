package com.interview.transaction.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.transaction.domain.AuditLog;
import com.interview.transaction.domain.Transaction;
import com.interview.transaction.repository.AuditLogRepository;
import com.interview.transaction.repository.TransactionRepository;
import com.interview.transaction.service.exception.NotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The acquirer sends one message per settled transaction:
 * {"transactionId": 1, "amount": 49.99}
 *
 * Failures throw, so the container can retry and then dead letter the message.
 */
@Component
public class SettlementListener {

  private final TransactionRepository transactionRepository;
  private final AuditLogRepository auditLogRepository;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public SettlementListener(TransactionRepository transactionRepository,
      AuditLogRepository auditLogRepository, ObjectMapper objectMapper, Clock clock) {
    this.transactionRepository = transactionRepository;
    this.auditLogRepository = auditLogRepository;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @KafkaListener(topics = "settlements", groupId = "transaction-service")
  @Transactional
  public void onSettlement(String message) {
    JsonNode node;
    try {
      node = objectMapper.readTree(message);
    } catch (JsonProcessingException e) {
      throw new IllegalArgumentException("Unreadable settlement message", e);
    }
    if (node == null || !node.hasNonNull("transactionId") || !node.hasNonNull("amount")) {
      throw new IllegalArgumentException("Settlement message needs transactionId and amount");
    }
    Long transactionId = node.get("transactionId").asLong();
    BigDecimal amount = node.get("amount").decimalValue();

    Transaction transaction = transactionRepository.findById(transactionId)
        .orElseThrow(() -> new NotFoundException("Unknown transaction " + transactionId));
    // Idempotent: settle sets the amount and guards the state, so a redelivery changes nothing.
    transaction.settle(amount);
    transactionRepository.save(transaction);
    auditLogRepository.save(
        new AuditLog("acquirer", transactionId, "SETTLED", Instant.now(clock)));
  }
}
