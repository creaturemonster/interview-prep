package com.amigoscode.ledger;

/**
 * The stored outcome of a keyed (idempotent) transfer. Being a record, two receipts
 * with the same key, outcome and detail are {@code equals}, so a test — or a client —
 * can verify that a replay returned exactly the first attempt's result.
 *
 * @param idempotencyKey the client-supplied key the transfer was made under
 * @param succeeded      true if the money moved; false if it was refused for lack of funds
 * @param detail         why a failed transfer failed; null on success
 */
public record TransferReceipt(String idempotencyKey, boolean succeeded, String detail) {

    static TransferReceipt ok(String key) {
        return new TransferReceipt(key, true, null);
    }

    static TransferReceipt refused(String key, String detail) {
        return new TransferReceipt(key, false, detail);
    }
}
