package com.interview.transaction.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

// A request record, never the JPA entity: a client supplied id or status has nowhere to land.
public record CreateTransactionRequest(
    @NotBlank String reference,
    @NotNull @Positive BigDecimal amount,
    @NotBlank @Size(min = 3, max = 3) String currency,
    @NotBlank String cardNumber,
    String cardHolder,
    @NotBlank String cvv) {
}
