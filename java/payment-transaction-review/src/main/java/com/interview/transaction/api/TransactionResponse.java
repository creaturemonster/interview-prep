package com.interview.transaction.api;

import com.interview.transaction.domain.Transaction;
import java.math.BigDecimal;
import java.time.Instant;

// A response record: no card number, no CVV, no entity internals leave the service.
public record TransactionResponse(
    Long id,
    String merchantId,
    String reference,
    BigDecimal amount,
    BigDecimal fee,
    String currency,
    BigDecimal capturedAmount,
    BigDecimal refundedAmount,
    BigDecimal settledAmount,
    String status,
    String cardLastFour,
    Instant createdAt) {

  public static TransactionResponse from(Transaction t) {
    return new TransactionResponse(t.getId(), t.getMerchantId(), t.getReference(), t.getAmount(),
        t.getFee(), t.getCurrency(), t.getCapturedAmount(), t.getRefundedAmount(),
        t.getSettledAmount(), t.getStatus().name(), t.getCardLastFour(), t.getCreatedAt());
  }
}
