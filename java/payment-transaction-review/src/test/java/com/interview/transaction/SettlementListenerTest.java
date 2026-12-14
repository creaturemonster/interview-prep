package com.interview.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.interview.transaction.domain.Transaction;
import com.interview.transaction.domain.TransactionStatus;
import com.interview.transaction.messaging.SettlementListener;
import com.interview.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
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

  // Defect 27 (full fix): tests seed their own rows and use the returned ids.
  // Nothing here reads the old V2 migration seed rows (ids 1 to 5).
  private Transaction seedCaptured(String amount) {
    Transaction t = new Transaction();
    t.setMerchantId("merchant-a");
    t.setReference("settle-" + UUID.randomUUID());
    t.setAmount(new BigDecimal(amount));
    t.setCurrency("EUR");
    t.setStatus(TransactionStatus.AUTHORIZED);
    t.setCreatedAt(Instant.now());
    t.capture(null);
    return transactionRepository.save(t);
  }

  private Transaction seedAuthorised(String amount) {
    Transaction t = new Transaction();
    t.setMerchantId("merchant-a");
    t.setReference("settle-" + UUID.randomUUID());
    t.setAmount(new BigDecimal(amount));
    t.setCurrency("EUR");
    t.setStatus(TransactionStatus.AUTHORIZED);
    t.setCreatedAt(Instant.now());
    return transactionRepository.save(t);
  }

  @Test
  void sameMessageTwiceSettlesOnce() {
    Transaction seeded = seedCaptured("120.00");
    listener.onSettlement("{\"transactionId\": " + seeded.getId() + ", \"amount\": 120.00}");
    listener.onSettlement("{\"transactionId\": " + seeded.getId() + ", \"amount\": 120.00}");
    Transaction t = transactionRepository.findById(seeded.getId()).orElseThrow();
    assertThat(t.getSettledAmount()).isEqualByComparingTo(new BigDecimal("120.00"));
    assertThat(t.getStatus()).isEqualTo(TransactionStatus.SETTLED);
  }

  @Test
  void badMessagesThrow() {
    assertThatThrownBy(() -> listener.onSettlement("not json"));
    assertThatThrownBy(() -> listener.onSettlement("{\"transactionId\": 999999}"));
    assertThatThrownBy(() -> listener.onSettlement("{\"transactionId\": 999999, \"amount\": 1}"));
  }

  @Test
  void voidedTransactionCannotSettle() {
    Transaction t = seedAuthorised("49.99");
    t.voidIt();
    transactionRepository.save(t);
    long id = t.getId();
    assertThatThrownBy(() -> listener.onSettlement(
        "{\"transactionId\": " + id + ", \"amount\": 49.99}"));
  }
}
