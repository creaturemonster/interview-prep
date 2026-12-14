package com.amigoscode.arrays;

import java.util.Objects;

/** An order placed today, and the delivery zone it belongs to. */
public record Order(String id, String zone) {
    public Order {
        Objects.requireNonNull(zone, "zone");
    }
}
