package com.interview.transaction.api;

import com.interview.transaction.domain.Transaction;
import com.interview.transaction.service.TransactionService;
import com.interview.transaction.service.exception.UnauthorizedException;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

  private static final Logger log = LoggerFactory.getLogger(TransactionController.class);

  private final TransactionService transactionService;

  public TransactionController(TransactionService transactionService) {
    this.transactionService = transactionService;
  }

  // The merchant always comes from the token, never from a parameter or the body.
  private static String merchantId(Jwt jwt) {
    if (jwt == null) {
      throw new UnauthorizedException("Missing token");
    }
    String merchantId = jwt.getClaimAsString("merchant_id");
    if (merchantId == null || merchantId.isBlank()) {
      throw new UnauthorizedException("Token has no merchant_id claim");
    }
    return merchantId;
  }

  @PostMapping("/create")
  public ResponseEntity<TransactionResponse> create(@AuthenticationPrincipal Jwt jwt,
      @Valid @RequestBody CreateTransactionRequest request) {
    Transaction created = transactionService.create(merchantId(jwt), request);
    // Ids only in the log: the request holds card data and is never printed.
    log.info("Created transaction {} for reference {}", created.getId(), created.getReference());
    return ResponseEntity.status(HttpStatus.CREATED).body(TransactionResponse.from(created));
  }

  @GetMapping("/{id}")
  public TransactionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
    return TransactionResponse.from(transactionService.getOwned(merchantId(jwt), id));
  }

  @GetMapping
  public List<TransactionResponse> list(@AuthenticationPrincipal Jwt jwt,
      @RequestParam(required = false) String merchantId,
      @RequestParam(required = false) String status) {
    return transactionService.findByMerchant(merchantId(jwt), status).stream()
        .map(TransactionResponse::from)
        .toList();
  }

  @GetMapping("/search")
  public List<TransactionResponse> search(@AuthenticationPrincipal Jwt jwt,
      @RequestParam String reference) {
    return transactionService.searchByReference(merchantId(jwt), reference).stream()
        .map(TransactionResponse::from)
        .toList();
  }

  @PostMapping("/{id}/capture")
  public TransactionResponse capture(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
      @RequestParam(required = false) BigDecimal amount,
      @Valid @RequestBody(required = false) CaptureRequest request) {
    BigDecimal effective = request != null && request.amount() != null ? request.amount() : amount;
    return TransactionResponse.from(transactionService.capture(merchantId(jwt), id, effective));
  }

  @PostMapping("/{id}/refund")
  public RefundResponse refund(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
      @RequestParam(required = false) BigDecimal amount,
      @RequestParam(required = false) String reason,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) RefundRequest request) {
    BigDecimal effectiveAmount = request != null && request.amount() != null
        ? request.amount() : amount;
    String effectiveReason = request != null && request.reason() != null
        ? request.reason() : reason;
    return RefundResponse.from(transactionService.refund(merchantId(jwt), id, effectiveAmount,
        effectiveReason, idempotencyKey));
  }

  // Void is a POST: a GET must never change state.
  @PostMapping("/{id}/void")
  public TransactionResponse voidTransaction(@AuthenticationPrincipal Jwt jwt,
      @PathVariable Long id) {
    return TransactionResponse.from(transactionService.voidTransaction(merchantId(jwt), id));
  }
}
