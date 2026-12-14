package com.amigoscode.ledger;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * In-memory ledger: the single owner of every money rule.
 *
 * <p>All balance mutations run under one lock. That is deliberately simple: a transfer touches
 * two accounts, and one lock makes the debit-plus-credit indivisible and deadlock impossible.
 * (Per-account locks taken in id order would scale further; one lock is enough for one process.)
 * Callers — HTTP handlers, batch jobs, tests — all get the same rules because the rules live
 * here and nowhere else.
 */
public final class Ledger {

    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();
    private final Map<String, TransferReceipt> receipts = new ConcurrentHashMap<>();
    private final ReentrantLock lock = new ReentrantLock();

    public void open(String accountId, BigDecimal openingBalance) {
        requireId(accountId);
        if (openingBalance == null) {
            throw new IllegalArgumentException("opening balance is required");
        }
        if (openingBalance.signum() < 0) {
            throw new IllegalArgumentException("opening balance must not be negative");
        }
        lock.lock();
        try {
            if (balances.putIfAbsent(accountId, openingBalance) != null) {
                throw new IllegalArgumentException("account already exists: " + accountId);
            }
        } finally {
            lock.unlock();
        }
    }

    public BigDecimal balance(String accountId) {
        requireId(accountId);
        BigDecimal balance = balances.get(accountId);
        if (balance == null) {
            throw new AccountNotFoundException(accountId);
        }
        return balance;
    }

    public void deposit(String accountId, BigDecimal amount) {
        requirePositive(amount);
        lock.lock();
        try {
            balances.put(accountId, balance(accountId).add(amount));
        } finally {
            lock.unlock();
        }
    }

    public void withdraw(String accountId, BigDecimal amount) {
        requirePositive(amount);
        lock.lock();
        try {
            BigDecimal current = balance(accountId);
            if (current.compareTo(amount) < 0) {
                throw new InsufficientFundsException(accountId);
            }
            balances.put(accountId, current.subtract(amount));
        } finally {
            lock.unlock();
        }
    }

    public void transfer(String fromId, String toId, BigDecimal amount) {
        requirePositive(amount);
        requireId(fromId);
        requireId(toId);
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("cannot transfer to the same account");
        }
        lock.lock();
        try {
            BigDecimal from = balance(fromId);
            BigDecimal to = balance(toId);
            if (from.compareTo(amount) < 0) {
                throw new InsufficientFundsException(fromId);
            }
            balances.put(fromId, from.subtract(amount));
            balances.put(toId, to.add(amount));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Idempotent transfer: the first call with a key attempts the transfer and stores the
     * outcome; later calls with the same key return the stored receipt without moving money.
     * {@code computeIfAbsent} makes check-then-act one atomic step, so racing retries still
     * move money only once.
     *
     * <p>Only a genuinely attempted transfer is stored: success, or insufficient funds. A
     * request that fails validation (bad amount, same account, unknown account, blank id)
     * throws exactly as the unkeyed transfer does, and because the mapping function threw,
     * nothing is stored — a corrected retry with the same key is attempted fresh. In
     * production this map belongs in Postgres or Redis with a TTL, not in process memory.
     */
    public TransferReceipt transfer(String idempotencyKey, String fromId, String toId, BigDecimal amount) {
        requireId(idempotencyKey);
        return receipts.computeIfAbsent(idempotencyKey, key -> {
            try {
                transfer(fromId, toId, amount);
                return TransferReceipt.success(key);
            } catch (InsufficientFundsException e) {
                return TransferReceipt.failure(key, e.getMessage());
            }
        });
    }

    private static void requireId(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("amount is required");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
