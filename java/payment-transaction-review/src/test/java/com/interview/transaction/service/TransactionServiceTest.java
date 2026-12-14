package com.interview.transaction.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.interview.transaction.domain.Transaction;
import com.interview.transaction.domain.TransactionStatus;
import com.interview.transaction.service.exception.BusinessRuleException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TransactionServiceTest {

  private Transaction authorised(String amount) {
    Transaction t = new Transaction();
    t.setMerchantId("merchant-a");
    t.setReference("order-1");
    t.setAmount(new BigDecimal(amount));
    t.setCurrency("EUR");
    t.setStatus(TransactionStatus.AUTHORIZED);
    return t;
  }

  private Transaction captured(String amount) {
    Transaction t = authorised(amount);
    t.capture(null);
    return t;
  }

  @Test
  void captureAllSetsCaptured() {
    Transaction t = authorised("100.00");
    t.capture(null);
    assertEquals(TransactionStatus.CAPTURED, t.getStatus());
    assertEquals(0, new BigDecimal("100.00").compareTo(t.getCapturedAmount()));
  }

  @Test
  void captureAboveAuthorisedIsRejected() {
    Transaction t = authorised("100.00");
    assertThrows(BusinessRuleException.class, () -> t.capture(new BigDecimal("100.01")));
  }

  @Test
  void negativeRefundIsRejected() {
    Transaction t = captured("100.00");
    assertThrows(BusinessRuleException.class, () -> t.refund(new BigDecimal("-5.00")));
  }

  @Test
  void partialRefundKeepsPartialStatusThenFullRefundCompletes() {
    Transaction t = captured("100.00");
    t.refund(new BigDecimal("40.00"));
    assertEquals(TransactionStatus.PARTIALLY_REFUNDED, t.getStatus());
    t.refund(new BigDecimal("60.00"));
    assertEquals(TransactionStatus.REFUNDED, t.getStatus());
  }

  @Test
  void refundAboveCapturedIsRejected() {
    Transaction t = captured("100.00");
    assertThrows(BusinessRuleException.class, () -> t.refund(new BigDecimal("100.01")));
  }

  @Test
  void moneyIsExactInDecimals() {
    Transaction t = captured("0.30");
    t.refund(new BigDecimal("0.10"));
    // With double arithmetic this second refund was rejected as exceeding the captured amount.
    t.refund(new BigDecimal("0.20"));
    assertEquals(TransactionStatus.REFUNDED, t.getStatus());
  }

  @Test
  void voidOnlyWorksOnAuthorised() {
    Transaction t = captured("100.00");
    assertThrows(BusinessRuleException.class, t::voidIt);
    Transaction a = authorised("10.00");
    a.voidIt();
    assertEquals(TransactionStatus.VOIDED, a.getStatus());
  }

  @Test
  void settlementIsIdempotentAndVoidedCannotSettle() {
    Transaction t = captured("120.00");
    t.settle(new BigDecimal("120.00"));
    t.settle(new BigDecimal("120.00"));
    assertEquals(0, new BigDecimal("120.00").compareTo(t.getSettledAmount()));
    Transaction v = authorised("10.00");
    v.voidIt();
    assertThrows(BusinessRuleException.class, () -> v.settle(new BigDecimal("10.00")));
  }
}
