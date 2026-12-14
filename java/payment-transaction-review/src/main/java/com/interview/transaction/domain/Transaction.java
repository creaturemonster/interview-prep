package com.interview.transaction.domain;

import com.interview.transaction.service.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "transactions")
public class Transaction {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String merchantId;

  @Column(nullable = false)
  private String reference;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal fee = BigDecimal.ZERO;

  @Column(nullable = false, length = 3)
  private String currency;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal capturedAmount = BigDecimal.ZERO;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal refundedAmount = BigDecimal.ZERO;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal settledAmount = BigDecimal.ZERO;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private TransactionStatus status;

  // The full card number is never stored. Only a vault style token and the last four digits.
  private String cardToken;

  @Column(length = 4)
  private String cardLastFour;

  private String cardHolder;

  @Column(nullable = false)
  private Instant createdAt;

  @Version
  private Long version;

  @OneToMany(mappedBy = "transaction", fetch = FetchType.LAZY)
  private List<Refund> refunds = new ArrayList<>();

  public void capture(BigDecimal requested) {
    if (status != TransactionStatus.AUTHORIZED) {
      throw new BusinessRuleException("Transaction cannot be captured in status " + status);
    }
    BigDecimal toCapture = requested == null ? amount : requested;
    if (toCapture.signum() <= 0) {
      throw new BusinessRuleException("Capture amount must be greater than zero");
    }
    if (capturedAmount.add(toCapture).compareTo(amount) > 0) {
      throw new BusinessRuleException("Capture amount exceeds the authorised amount");
    }
    capturedAmount = capturedAmount.add(toCapture);
    if (capturedAmount.compareTo(amount) == 0) {
      status = TransactionStatus.CAPTURED;
    }
  }

  public void refund(BigDecimal refundAmount) {
    if (status != TransactionStatus.CAPTURED && status != TransactionStatus.PARTIALLY_REFUNDED) {
      throw new BusinessRuleException("Transaction is not refundable in status " + status);
    }
    if (refundAmount == null || refundAmount.signum() <= 0) {
      throw new BusinessRuleException("Refund amount must be greater than zero");
    }
    if (refundedAmount.add(refundAmount).compareTo(capturedAmount) > 0) {
      throw new BusinessRuleException("Refund exceeds captured amount");
    }
    refundedAmount = refundedAmount.add(refundAmount);
    status = refundedAmount.compareTo(capturedAmount) == 0
        ? TransactionStatus.REFUNDED
        : TransactionStatus.PARTIALLY_REFUNDED;
  }

  public void voidIt() {
    if (status != TransactionStatus.AUTHORIZED) {
      throw new BusinessRuleException("Only an authorised transaction can be voided");
    }
    status = TransactionStatus.VOIDED;
  }

  public void settle(BigDecimal settled) {
    if (status == TransactionStatus.VOIDED || status == TransactionStatus.FAILED) {
      throw new BusinessRuleException("A " + status + " transaction cannot settle");
    }
    // Set, never add: a redelivered settlement message must not double the amount.
    settledAmount = settled;
    status = TransactionStatus.SETTLED;
  }

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getMerchantId() { return merchantId; }
  public void setMerchantId(String merchantId) { this.merchantId = merchantId; }
  public String getReference() { return reference; }
  public void setReference(String reference) { this.reference = reference; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal amount) { this.amount = amount; }
  public BigDecimal getFee() { return fee; }
  public void setFee(BigDecimal fee) { this.fee = fee; }
  public String getCurrency() { return currency; }
  public void setCurrency(String currency) { this.currency = currency; }
  public BigDecimal getCapturedAmount() { return capturedAmount; }
  public void setCapturedAmount(BigDecimal capturedAmount) { this.capturedAmount = capturedAmount; }
  public BigDecimal getRefundedAmount() { return refundedAmount; }
  public void setRefundedAmount(BigDecimal refundedAmount) { this.refundedAmount = refundedAmount; }
  public BigDecimal getSettledAmount() { return settledAmount; }
  public void setSettledAmount(BigDecimal settledAmount) { this.settledAmount = settledAmount; }
  public TransactionStatus getStatus() { return status; }
  public void setStatus(TransactionStatus status) { this.status = status; }
  public String getCardToken() { return cardToken; }
  public void setCardToken(String cardToken) { this.cardToken = cardToken; }
  public String getCardLastFour() { return cardLastFour; }
  public void setCardLastFour(String cardLastFour) { this.cardLastFour = cardLastFour; }
  public String getCardHolder() { return cardHolder; }
  public void setCardHolder(String cardHolder) { this.cardHolder = cardHolder; }
  public Instant getCreatedAt() { return createdAt; }
  public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
  public Long getVersion() { return version; }
  public void setVersion(Long version) { this.version = version; }
  public List<Refund> getRefunds() { return refunds; }
  public void setRefunds(List<Refund> refunds) { this.refunds = refunds; }

  @Override
  public String toString() {
    // Ids and amounts only: card data never goes to the log.
    return "Transaction{id=" + id + ", merchantId=" + merchantId + ", reference=" + reference
        + ", amount=" + amount + ", currency=" + currency + ", status=" + status + "}";
  }
}
