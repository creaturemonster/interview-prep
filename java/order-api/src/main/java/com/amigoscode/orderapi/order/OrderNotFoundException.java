package com.amigoscode.orderapi.order;

import java.util.UUID;

/** No order with this id exists. Mapped to a 404 ProblemDetail. */
public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(UUID id) {
        super("Order not found: " + id);
    }
}
