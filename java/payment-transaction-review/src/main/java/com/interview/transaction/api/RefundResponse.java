package com.interview.transaction.api;

import com.interview.transaction.domain.Refund;
import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(Long id, Long transactionId, BigDecimal amount, String reason,
    Instant createdAt) {

  public static RefundResponse from(Refund r) {
    return new RefundResponse(r.getId(), r.getTransaction().getId(), r.getAmount(), r.getReason(),
        r.getCreatedAt());
  }
}
