package com.interview.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interview.transaction.domain.Transaction;
import com.interview.transaction.domain.TransactionStatus;
import com.interview.transaction.messaging.SettlementListener;
import com.interview.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
    "spring.kafka.listener.auto-startup=false",
    "spring.kafka.bootstrap-servers=localhost:1",
    "spring.kafka.producer.properties.max.block.ms=200",
    "app.outbox.relay.enabled=false"})
@Transactional
class SettlementListenerTest {

  @Autowired
  private SettlementListener listener;

  @Autowired
  private TransactionRepository transactionRepository;

  @Test
  void sameMessageTwiceSettlesOnce() {
    listener.onSettlement("{\"transactionId\": 3, \"amount\": 120.00}");
    listener.onSettlement("{\"transactionId\": 3, \"amount\": 120.00}");
    Transaction t = transactionRepository.findById(3L).orElseThrow();
    assertThat(t.getSettledAmount()).isEqualByComparingTo(new BigDecimal("120.00"));
    assertThat(t.getStatus()).isEqualTo(TransactionStatus.SETTLED);
  }

  @Test
  void badMessagesThrow() {
    assertThatThrownBy(() -> listener.onSettlement("not json"));
    assertThatThrownBy(() -> listener.onSettlement("{\"transactionId\": 3}"));
    assertThatThrownBy(() -> listener.onSettlement("{\"transactionId\": 999999, \"amount\": 1}"));
  }

  @Test
  void voidedTransactionCannotSettle() {
    Transaction t = transactionRepository.findById(1L).orElseThrow();
    t.setStatus(TransactionStatus.VOIDED);
    transactionRepository.save(t);
    assertThatThrownBy(() -> listener.onSettlement("{\"transactionId\": 1, \"amount\": 49.99}"));
  }
}
