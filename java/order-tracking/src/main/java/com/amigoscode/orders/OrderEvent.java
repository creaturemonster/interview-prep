package com.amigoscode.orders;

import java.time.Instant;
import java.util.Objects;

public record OrderEvent(String eventId, String orderId, long sequence, OrderState state,
                         Instant occurredAt, OrderDetails order) {
    public OrderEvent {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(order, "order");
        if (eventId.isBlank()) throw new IllegalArgumentException("eventId must not be blank");
        if (orderId.isBlank()) throw new IllegalArgumentException("orderId must not be blank");
        if (sequence < 1) throw new IllegalArgumentException("sequence must be >= 1");
    }
}
