package com.amigoscode.orderapi.order;

import java.util.UUID;

/** The order exists but is no longer CREATED, so its items cannot change. Mapped to 409. */
public class OrderNotModifiableException extends RuntimeException {
    public OrderNotModifiableException(UUID id) {
        super("Order is no longer CREATED and cannot be changed: " + id);
    }
}
