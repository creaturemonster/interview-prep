package com.amigoscode.ledger;

import java.math.BigDecimal;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A single ledger account: an id, a balance, and the lock that guards the balance.
 *
 * <p>The lock lives on the account, not on the ledger, so operations on unrelated
 * accounts never wait for each other. The mutation methods ({@link #credit} and
 * {@link #debit}) do not lock themselves: the caller must already hold {@link #lock()}
 * so that a balance check and the write it justifies happen in one locked section.
 * {@link #readBalance()} is the exception: it takes the lock itself, which is safe
 * even for a caller already holding it because {@link ReentrantLock} is reentrant.
 */
final class Account {

    private final String id;
    private final ReentrantLock lock = new ReentrantLock();
    private BigDecimal balance;

    Account(String id, BigDecimal openingBalance) {
        this.id = id;
        this.balance = openingBalance;
    }

    String id() {
        return id;
    }

    ReentrantLock lock() {
        return lock;
    }

    /** Current balance; takes this account's lock (reentrantly if the caller holds it). */
    BigDecimal readBalance() {
        lock.lock();
        try {
            return balance;
        } finally {
            lock.unlock();
        }
    }

    /** Adds money. Caller must hold {@link #lock()}. */
    void credit(BigDecimal amount) {
        requireLockHeld();
        balance = balance.add(amount);
    }

    /** Removes money. Caller must hold {@link #lock()} and must have checked funds first. */
    void debit(BigDecimal amount) {
        requireLockHeld();
        balance = balance.subtract(amount);
    }

    private void requireLockHeld() {
        if (!lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("account " + id + " mutated without holding its lock");
        }
    }
}
