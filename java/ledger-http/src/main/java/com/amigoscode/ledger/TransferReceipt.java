package com.amigoscode.ledger;

/**
 * The remembered outcome of a keyed (idempotent) transfer. {@code reason} is null on success
 * and carries the failure message (for example insufficient funds) on failure.
 */
public record TransferReceipt(String idempotencyKey, boolean succeeded, String reason) {

    public static TransferReceipt success(String idempotencyKey) {
        return new TransferReceipt(idempotencyKey, true, null);
    }

    public static TransferReceipt failure(String idempotencyKey, String reason) {
        return new TransferReceipt(idempotencyKey, false, reason);
    }
}
