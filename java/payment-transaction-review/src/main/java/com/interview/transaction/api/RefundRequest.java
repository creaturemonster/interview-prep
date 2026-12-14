package com.interview.transaction.api;

import java.math.BigDecimal;

public record RefundRequest(BigDecimal amount, String reason) {
}
