package com.interview.transaction.service;

import com.interview.transaction.api.CreateTransactionRequest;
import com.interview.transaction.domain.AuditLog;
import com.interview.transaction.domain.Refund;
import com.interview.transaction.domain.Transaction;
import com.interview.transaction.domain.TransactionStatus;
import com.interview.transaction.config.FeeConfig;
import com.interview.transaction.messaging.TransactionEventPublisher;
import com.interview.transaction.repository.AuditLogRepository;
import com.interview.transaction.repository.RefundRepository;
import com.interview.transaction.repository.TransactionRepository;
import com.interview.transaction.service.exception.BadRequestException;
import com.interview.transaction.service.exception.ConflictException;
import com.interview.transaction.service.exception.NotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

  private static final int MAX_PAGE_SIZE = 200;

  private final TransactionRepository transactionRepository;
  private final RefundRepository refundRepository;
  private final AuditLogRepository auditLogRepository;
  private final TransactionEventPublisher eventPublisher;
  private final Clock clock;
  private final FeeConfig feeConfig;

  public TransactionService(TransactionRepository transactionRepository,
      RefundRepository refundRepository,
      AuditLogRepository auditLogRepository,
      TransactionEventPublisher eventPublisher,
      Clock clock,
      FeeConfig feeConfig) {
    this.transactionRepository = transactionRepository;
    this.refundRepository = refundRepository;
    this.auditLogRepository = auditLogRepository;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
    this.feeConfig = feeConfig;
  }

  @Transactional
  public Transaction create(String merchantId, CreateTransactionRequest request) {
    // Idempotent create: the same reference from the same merchant returns the first transaction.
    return transactionRepository.findByMerchantIdAndReference(merchantId, request.reference())
        .orElseGet(() -> {
          Transaction transaction = new Transaction();
          transaction.setMerchantId(merchantId);
          transaction.setReference(request.reference());
          transaction.setAmount(request.amount());
          transaction.setCurrency(request.currency());
          // Defect 33 (full fix): the fee resolves through FeeConfig, so a
          // per-merchant or per-currency override applies when one is configured.
          transaction.setFee(feeConfig.feeFor(merchantId, request.currency(), request.amount())
              .setScale(2, RoundingMode.HALF_UP));
          transaction.setStatus(TransactionStatus.AUTHORIZED);
          // The CVV is used for the authorisation call only and is never stored.
          // The card number goes to the vault; we keep its token and last four digits.
          transaction.setCardToken(tokenise(request.cardNumber()));
          transaction.setCardLastFour(lastFour(request.cardNumber()));
          transaction.setCardHolder(request.cardHolder());
          transaction.setCreatedAt(Instant.now(clock));
          Transaction saved = transactionRepository.save(transaction);
          audit(merchantId, saved.getId(), "CREATED");
          eventPublisher.publish("TRANSACTION_AUTHORIZED", saved, saved.getAmount());
          return saved;
        });
  }

  @Transactional(readOnly = true)
  public Transaction getOwned(String merchantId, Long id) {
    return transactionRepository.findByIdAndMerchantId(id, merchantId)
        .orElseThrow(() -> new NotFoundException("Transaction not found"));
  }

  @Transactional(readOnly = true)
  public List<Transaction> findByMerchant(String merchantId, String status) {
    PageRequest page = PageRequest.of(0, MAX_PAGE_SIZE,
        Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    if (status == null || status.isBlank()) {
      return transactionRepository.findByMerchantId(merchantId, page);
    }
    TransactionStatus parsed;
    try {
      parsed = TransactionStatus.valueOf(status);
    } catch (IllegalArgumentException e) {
      throw new BadRequestException("Unknown status: " + status);
    }
    return transactionRepository.findByMerchantIdAndStatus(merchantId, parsed, page);
  }

  @Transactional(readOnly = true)
  public List<Transaction> searchByReference(String merchantId, String reference) {
    // A derived query with a bound parameter, scoped to the caller: no string built SQL.
    return transactionRepository
        .findByMerchantIdAndReferenceContainingIgnoreCaseOrderByCreatedAtDescIdDesc(
            merchantId, reference);
  }

  @Transactional
  public Transaction capture(String merchantId, Long id, BigDecimal amount) {
    Transaction transaction = getOwned(merchantId, id);
    transaction.capture(amount);
    Transaction saved = transactionRepository.save(transaction);
    audit(merchantId, saved.getId(), "CAPTURED");
    eventPublisher.publish("TRANSACTION_CAPTURED", saved, saved.getCapturedAmount());
    return saved;
  }

  @Transactional
  public Refund refund(String merchantId, Long id, BigDecimal amount, String reason,
      String idempotencyKey) {
    if (amount == null) {
      throw new BadRequestException("Refund amount is required");
    }
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      var existing = refundRepository.findByMerchantIdAndIdempotencyKey(merchantId, idempotencyKey);
      if (existing.isPresent()) {
        Refund first = existing.get();
        if (first.getAmount().compareTo(amount) != 0) {
          throw new ConflictException("Idempotency-Key was already used with a different amount");
        }
        return first;
      }
    }
    Transaction transaction = getOwned(merchantId, id);
    transaction.refund(amount);
    transactionRepository.save(transaction);

    Refund refund = new Refund();
    refund.setTransaction(transaction);
    refund.setMerchantId(merchantId);
    refund.setAmount(amount);
    refund.setReason(reason);
    refund.setIdempotencyKey(
        idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey);
    refund.setCreatedAt(Instant.now(clock));
    Refund saved = refundRepository.save(refund);
    audit(merchantId, transaction.getId(), "REFUNDED");
    // The refund event carries the refund amount, not the transaction amount.
    eventPublisher.publish("REFUND_CREATED", transaction, amount);
    return saved;
  }

  @Transactional
  public Transaction voidTransaction(String merchantId, Long id) {
    Transaction transaction = getOwned(merchantId, id);
    transaction.voidIt();
    Transaction saved = transactionRepository.save(transaction);
    audit(merchantId, saved.getId(), "VOIDED");
    eventPublisher.publish("TRANSACTION_VOIDED", saved, saved.getAmount());
    return saved;
  }

  private void audit(String actor, Long transactionId, String action) {
    auditLogRepository.save(new AuditLog(actor, transactionId, action, Instant.now(clock)));
  }

  private static String lastFour(String cardNumber) {
    String digits = cardNumber.replaceAll("\s", "");
    return digits.substring(Math.max(0, digits.length() - 4));
  }

  private static String tokenise(String cardNumber) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest(cardNumber.getBytes(StandardCharsets.UTF_8));
      return "tok_" + HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
