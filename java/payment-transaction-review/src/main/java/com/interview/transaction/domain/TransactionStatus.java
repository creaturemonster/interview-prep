package com.interview.transaction.domain;

public enum TransactionStatus {
  AUTHORIZED,
  CAPTURED,
  PARTIALLY_REFUNDED,
  REFUNDED,
  VOIDED,
  FAILED,
  SETTLED
}
