package com.interview.transaction.api;

import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record CaptureRequest(@Positive BigDecimal amount) {
}
