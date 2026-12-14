package com.amigoscode.orderapi.order;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * One line of an incoming order. Boxed types so a missing field arrives as {@code null} rather
 * than silently becoming {@code 0}. Story 3: a missing number is a validation error, and the
 * price ceiling (with quantity at most 50) keeps any realistic total far from overflowing.
 */
public record OrderItemRequest(
        @NotBlank String name,
        @NotNull @Min(1) @Max(50) Integer quantity,
        @NotNull @Positive @Max(1_000_000) Long priceCents) {
}
