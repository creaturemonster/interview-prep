package com.amigoscode.orderapi.order;

/** An idempotency key was reused with a different request body. Mapped to 422. */
public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException(String key) {
        super("Idempotency-Key was already used with a different request body: " + key);
    }
}
