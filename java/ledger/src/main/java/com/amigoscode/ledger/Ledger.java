package com.amigoscode.ledger;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory ledger, safe for many threads at once.
 *
 * <p>Thread-safety design, in three parts. One: every account carries its own lock,
 * so a transfer between two accounts never blocks a transfer between two others —
 * a single ledger-wide lock (or {@code synchronized} on {@code transfer}) would put
 * every transfer in the bank in one queue. Two: a transfer locks both accounts in a
 * global order, ascending account id, so an A-to-B transfer and a B-to-A transfer
 * contend for the same first lock instead of each holding one lock and waiting for
 * the other — no lock cycle, no deadlock. Three: the funds check runs inside the
 * locked section, together with the debit it guards, so two threads cannot both
 * pass the check against the same money and overdraw the account.
 *
 * <p>Every public method validates all of its input and resolves all accounts
 * before changing any balance, so a rejected call changes nothing.
 */
public final class Ledger {

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    /** Outcomes of keyed transfers, by idempotency key. In production this belongs
     *  in Postgres (unique constraint on the key, same transaction as the transfer)
     *  or Redis with a TTL; in memory it is lost on restart and grows without bound. */
    private final Map<String, TransferReceipt> receiptsByKey = new ConcurrentHashMap<>();

    // ---- Story 1: accounts -------------------------------------------------

    public void open(String accountId, BigDecimal openingBalance) {
        requireUsableId(accountId);
        if (openingBalance == null) {
            throw new IllegalArgumentException("opening balance must not be null");
        }
        if (openingBalance.signum() < 0) {
            throw new IllegalArgumentException("opening balance must not be negative: " + openingBalance);
        }
        // putIfAbsent makes "is this id free? then claim it" one atomic step, and a
        // rejected duplicate leaves the original account (and its balance) in place.
        Account previous = accounts.putIfAbsent(accountId, new Account(accountId, openingBalance));
        if (previous != null) {
            throw new IllegalArgumentException("account already exists: " + accountId);
        }
    }

    public BigDecimal balance(String accountId) {
        return lookup(accountId).readBalance();
    }

    public void deposit(String accountId, BigDecimal amount) {
        requirePositiveAmount(amount);
        Account account = lookup(accountId);
        account.lock().lock();
        try {
            account.credit(amount);
        } finally {
            account.lock().unlock();
        }
    }

    public void withdraw(String accountId, BigDecimal amount) {
        requirePositiveAmount(amount);
        Account account = lookup(accountId);
        account.lock().lock();
        try {
            requireFunds(account, amount);
            account.debit(amount);
        } finally {
            account.lock().unlock();
        }
    }

    // ---- Story 2 + 3: transfer ---------------------------------------------

    public void transfer(String fromId, String toId, BigDecimal amount) {
        requirePositiveAmount(amount);
        requireUsableId(fromId);
        requireUsableId(toId);
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("source and destination are the same account: " + fromId);
        }
        // Both lookups happen before either lock is taken or any balance moves, so an
        // unknown destination can never strand a debit on the source.
        Account from = lookup(fromId);
        Account to = lookup(toId);

        // Global lock order: the account with the smaller id is always locked first.
        Account firstLock = from.id().compareTo(to.id()) < 0 ? from : to;
        Account secondLock = firstLock == from ? to : from;

        firstLock.lock().lock();
        try {
            secondLock.lock().lock();
            try {
                requireFunds(from, amount);
                from.debit(amount);
                to.credit(amount);
            } finally {
                secondLock.lock().unlock();
            }
        } finally {
            firstLock.lock().unlock();
        }
    }

    // ---- Story 4: idempotency key -------------------------------------------

    /**
     * Transfer under an idempotency key. The first call with a given key performs the
     * transfer and stores its outcome; every later call with that key returns the
     * stored receipt without moving money again.
     *
     * <p>{@code computeIfAbsent} makes "have we seen this key? if not, run the
     * transfer and store the result" a single atomic step per key, so racing replays
     * still move money exactly once — a {@code get} then {@code put} version lets two
     * threads both observe "absent" and both transfer.
     *
     * <p>Only genuine attempts are stored: success, and refusal for insufficient
     * funds (returned as a receipt with {@code succeeded() == false}, not thrown).
     * A malformed request — bad amount, same account, unknown account — propagates
     * the same exception the unkeyed transfer throws, and because the mapping
     * function threw, nothing is stored: the caller may fix the request and reuse
     * the key.
     */
    public TransferReceipt transfer(String idempotencyKey, String fromId, String toId, BigDecimal amount) {
        requireUsableId(idempotencyKey);
        return receiptsByKey.computeIfAbsent(idempotencyKey, key -> {
            try {
                transfer(fromId, toId, amount);
                return TransferReceipt.ok(key);
            } catch (InsufficientFundsException e) {
                return TransferReceipt.refused(key, e.getMessage());
            }
        });
    }

    // ---- internals -----------------------------------------------------------

    /**
     * The one place an id becomes an account. Package-private so tests in this
     * package can reach an account's lock and prove unrelated accounts are not
     * serialised. A null id is reported as "not found" rather than letting
     * {@code ConcurrentHashMap.get(null)} throw a NullPointerException.
     */
    Account lookup(String accountId) {
        Account account = accountId == null ? null : accounts.get(accountId);
        if (account == null) {
            throw new AccountNotFoundException(accountId);
        }
        return account;
    }

    private static void requireFunds(Account account, BigDecimal amount) {
        // compareTo, not equals: BigDecimal.equals also compares scale (1.0 != 1.00).
        if (account.readBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(account.id());
        }
    }

    private static void requireUsableId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("account id must not be null or blank");
        }
    }

    private static void requirePositiveAmount(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
    }
}
