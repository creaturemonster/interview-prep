package com.amigoscode.sqltransfer;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Three ways to move money between two rows, plus a one-statement variant. Each method
 * opens its own session from the {@link Database}, runs one transaction, and either
 * commits or rolls back.
 *
 * <p>Shared validation for every variant: same source and destination, a null or
 * non-positive amount, and an unknown account are all rejected; insufficient funds
 * raises {@link InsufficientFundsException}; transferring the whole balance is allowed.
 */
public final class Transfers {

    /** Default retry budget for the optimistic variant. */
    static final int DEFAULT_MAX_OPTIMISTIC_ATTEMPTS = 100;

    private final Database db;
    private final int maxOptimisticAttempts;

    public Transfers(Database db) {
        this(db, DEFAULT_MAX_OPTIMISTIC_ATTEMPTS);
    }

    Transfers(Database db, int maxOptimisticAttempts) {
        this.db = db;
        this.maxOptimisticAttempts = maxOptimisticAttempts;
    }

    /** A balance together with the version it was read at. */
    public record Versioned(BigDecimal balance, int version) { }

    // ------------------------------------------------------------------
    // Shared validation
    // ------------------------------------------------------------------

    private static void validate(String fromId, String toId, BigDecimal amount) {
        if (fromId != null && fromId.equals(toId)) {
            throw new IllegalArgumentException("same account: " + fromId);
        }
        if (amount == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
    }

    // ------------------------------------------------------------------
    // SQL helpers (run on the given connection, never commit)
    // ------------------------------------------------------------------

    public static BigDecimal readBalance(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "select balance from accounts where id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("no such account: " + id);
                }
                return rs.getBigDecimal(1);
            }
        }
    }

    public static void writeBalance(Connection c, String id, BigDecimal balance) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "update accounts set balance = ? where id = ?")) {
            ps.setBigDecimal(1, balance);
            ps.setString(2, id);
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("no such account: " + id);
            }
        }
    }

    /** The naive read, check, debit, credit, without the commit. Both balances are read before either is written, so an unknown receiver fails before any debit. */
    public static void naiveSteps(Connection c, String fromId, String toId, BigDecimal amount) throws SQLException {
        validate(fromId, toId, amount);
        BigDecimal fromBalance = readBalance(c, fromId);
        if (fromBalance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(fromId);
        }
        BigDecimal toBalance = readBalance(c, toId);
        writeBalance(c, fromId, fromBalance.subtract(amount));
        writeBalance(c, toId, toBalance.add(amount));
    }

    /** The {@code SELECT ... FOR UPDATE} read: locks the row until the transaction ends. */
    public static BigDecimal lockAndRead(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "select balance from accounts where id = ? for update")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("no such account: " + id);
                }
                return rs.getBigDecimal(1);
            }
        }
    }

    public static Versioned readVersioned(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "select balance, version from accounts where id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("no such account: " + id);
                }
                return new Versioned(rs.getBigDecimal(1), rs.getInt(2));
            }
        }
    }

    /** Conditional update: writes only if the row is still at {@code expectedVersion}, and bumps the version. */
    public static boolean writeIfVersion(Connection c, String id, BigDecimal balance, int expectedVersion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "update accounts set balance = ?, version = version + 1 where id = ? and version = ?")) {
            ps.setBigDecimal(1, balance);
            ps.setString(2, id);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    // ------------------------------------------------------------------
    // Task 1: naive transfer
    // ------------------------------------------------------------------

    /** Story 1: read, check, debit, credit, commit. Correct alone, wrong under concurrency. */
    public void transferNaive(String fromId, String toId, BigDecimal amount) {
        validate(fromId, toId, amount);
        try (Connection c = db.connect()) {
            try {
                naiveSteps(c, fromId, toId, amount);
                c.commit();
            } catch (RuntimeException | SQLException e) {
                rollbackQuietly(c);
                throw rethrow(e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("could not close connection", e);
        }
    }

    // ------------------------------------------------------------------
    // Task 3: pessimistic locking
    // ------------------------------------------------------------------

    /** Story 3: SELECT ... FOR UPDATE on both rows, in id order, then the same steps. */
    public void transferPessimistic(String fromId, String toId, BigDecimal amount) {
        validate(fromId, toId, amount);
        try (Connection c = db.connect()) {
            try {
                // Lock in id order so two opposite transfers cannot deadlock each other.
                String firstId = fromId.compareTo(toId) < 0 ? fromId : toId;
                String secondId = firstId.equals(fromId) ? toId : fromId;
                BigDecimal firstBalance = lockAndRead(c, firstId);
                BigDecimal secondBalance = lockAndRead(c, secondId);
                BigDecimal fromBalance = firstId.equals(fromId) ? firstBalance : secondBalance;
                BigDecimal toBalance = firstId.equals(fromId) ? secondBalance : firstBalance;
                if (fromBalance.compareTo(amount) < 0) {
                    throw new InsufficientFundsException(fromId);
                }
                writeBalance(c, fromId, fromBalance.subtract(amount));
                writeBalance(c, toId, toBalance.add(amount));
                c.commit();
            } catch (RuntimeException | SQLException e) {
                rollbackQuietly(c);
                throw rethrow(e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("could not close connection", e);
        }
    }

    // ------------------------------------------------------------------
    // Task 4: optimistic locking
    // ------------------------------------------------------------------

    /** Story 4: version column; UPDATE ... WHERE version = ?; retry when 0 rows changed. */
    public void transferOptimistic(String fromId, String toId, BigDecimal amount) {
        validate(fromId, toId, amount);
        for (int attempt = 1; attempt <= maxOptimisticAttempts; attempt++) {
            boolean conflict = false;
            try (Connection c = db.connect()) {
                try {
                    Versioned from = readVersioned(c, fromId);
                    Versioned to = readVersioned(c, toId);
                    if (from.balance().compareTo(amount) < 0) {
                        throw new InsufficientFundsException(fromId);
                    }
                    // Writes in id order: a plain UPDATE takes a row lock, so writing
                    // in transfer order would deadlock opposite-direction transfers.
                    String firstId = fromId.compareTo(toId) < 0 ? fromId : toId;
                    boolean firstIsFrom = firstId.equals(fromId);
                    Versioned first = firstIsFrom ? from : to;
                    Versioned second = firstIsFrom ? to : from;
                    String secondId = firstIsFrom ? toId : fromId;
                    BigDecimal firstNew = firstIsFrom
                            ? first.balance().subtract(amount) : first.balance().add(amount);
                    BigDecimal secondNew = firstIsFrom
                            ? second.balance().add(amount) : second.balance().subtract(amount);
                    if (!writeIfVersion(c, firstId, firstNew, first.version())) {
                        conflict = true;
                    } else if (!writeIfVersion(c, secondId, secondNew, second.version())) {
                        conflict = true;
                    }
                    if (conflict) {
                        c.rollback();
                    } else {
                        c.commit();
                        return;
                    }
                } catch (RuntimeException | SQLException e) {
                    rollbackQuietly(c);
                    throw rethrow(e);
                }
            } catch (SQLException e) {
                throw new IllegalStateException("could not close connection", e);
            }
            if (attempt < maxOptimisticAttempts) {
                backoff(attempt);
            }
        }
        throw new IllegalStateException("gave up after " + maxOptimisticAttempts + " attempts");
    }

    /** Small jittered backoff so contending threads do not collide in lock-step on retry. */
    private static void backoff(int attempt) {
        long cap = Math.min(50L, 2L * attempt);
        long sleepMs = ThreadLocalRandom.current().nextLong(1, cap + 1);
        try {
            Thread.sleep(sleepMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while retrying optimistic transfer", e);
        }
    }

    // ------------------------------------------------------------------
    // Task 5: one-statement transfer
    // ------------------------------------------------------------------

    /**
     * Story 5: each side is a single UPDATE. The debit carries its own guard
     * ({@code balance >= ?}), so the database locks the row, re-evaluates the guard
     * against the current committed value and applies the change atomically; no
     * separate read can go stale. Rows are still written in id order because each
     * UPDATE holds its row lock until commit, so opposite-direction transfers
     * writing in transfer order could deadlock.
     */
    public void transferOneStatement(String fromId, String toId, BigDecimal amount) {
        validate(fromId, toId, amount);
        try (Connection c = db.connect()) {
            try {
                String firstId = fromId.compareTo(toId) < 0 ? fromId : toId;
                boolean firstIsFrom = firstId.equals(fromId);
                String secondId = firstIsFrom ? toId : fromId;
                applyOneStatementSide(c, firstId, firstIsFrom, fromId, amount);
                applyOneStatementSide(c, secondId, !firstIsFrom, fromId, amount);
                c.commit();
            } catch (RuntimeException | SQLException e) {
                rollbackQuietly(c);
                throw rethrow(e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("could not close connection", e);
        }
    }

    private static void applyOneStatementSide(Connection c, String id, boolean isDebit,
                                              String fromId, BigDecimal amount) throws SQLException {
        int updated;
        if (isDebit) {
            try (PreparedStatement ps = c.prepareStatement(
                    "update accounts set balance = balance - ? where id = ? and balance >= ?")) {
                ps.setBigDecimal(1, amount);
                ps.setString(2, id);
                ps.setBigDecimal(3, amount);
                updated = ps.executeUpdate();
            }
            if (updated == 0) {
                // 0 rows is ambiguous: the account may not exist, or the guard failed.
                // readBalance throws the no-such-account error if it does not exist.
                readBalance(c, id);
                throw new InsufficientFundsException(fromId);
            }
        } else {
            try (PreparedStatement ps = c.prepareStatement(
                    "update accounts set balance = balance + ? where id = ?")) {
                ps.setBigDecimal(1, amount);
                ps.setString(2, id);
                updated = ps.executeUpdate();
            }
            if (updated == 0) {
                throw new IllegalArgumentException("no such account: " + id);
            }
        }
    }

    // ------------------------------------------------------------------

    private static void rollbackQuietly(Connection c) {
        try {
            c.rollback();
        } catch (SQLException ignored) {
            // the original failure is the one that matters
        }
    }

    private static RuntimeException rethrow(Exception e) {
        if (e instanceof RuntimeException re) {
            return re;
        }
        return new IllegalStateException("transfer failed", e);
    }
}
