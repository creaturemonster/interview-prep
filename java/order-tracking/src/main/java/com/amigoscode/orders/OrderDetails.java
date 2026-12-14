package com.amigoscode.orders;

import java.time.Instant;
import java.util.Objects;

public record OrderDetails(String restaurantId, String zoneId, Instant placedAt, Instant promisedBy) {
    public OrderDetails {
        Objects.requireNonNull(restaurantId, "restaurantId");
        Objects.requireNonNull(zoneId, "zoneId");
        Objects.requireNonNull(placedAt, "placedAt");
        Objects.requireNonNull(promisedBy, "promisedBy");
        if (restaurantId.isBlank()) throw new IllegalArgumentException("restaurantId must not be blank");
        if (zoneId.isBlank()) throw new IllegalArgumentException("zoneId must not be blank");
        if (promisedBy.isBefore(placedAt)) throw new IllegalArgumentException("promisedBy must not be before placedAt");
    }
}
