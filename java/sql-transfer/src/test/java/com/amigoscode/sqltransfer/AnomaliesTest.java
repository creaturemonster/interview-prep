package com.amigoscode.sqltransfer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scripted two-session tests: each one makes a race deterministic and asserts what
 * actually happens, including the wrong answer where the point is to document a bug.
 */
class AnomaliesTest {

    Database db;
    Transfers transfers;

    @BeforeEach
    void setUp() {
        db = new Database();
        db.createAccount("A", new BigDecimal("100.00"));
        db.createAccount("B", new BigDecimal("50.00"));
        transfers = new Transfers(db);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void lostUpdateUnderReadCommitted() throws Exception {
        AtomicReference<BigDecimal> s1ReadA = new AtomicReference<>();
        AtomicReference<BigDecimal> s2ReadA = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> s1ReadA.set(Transfers.readBalance(c, "A")));
            s2.step(c -> s2ReadA.set(Transfers.readBalance(c, "A")));
            // session 1 sends 30 from A to B, based on its read of 100 / 50
            s1.step(c -> {
                Transfers.writeBalance(c, "A", new BigDecimal("70.00"));
                Transfers.writeBalance(c, "B", new BigDecimal("80.00"));
                c.commit();
            });
            // session 2 sends 50 from A to B, still based on its stale read of 100 / 50
            s2.step(c -> {
                Transfers.writeBalance(c, "A", new BigDecimal("50.00"));
                Transfers.writeBalance(c, "B", new BigDecimal("100.00"));
                c.commit();
            });
        });
        assertThat(s1ReadA.get()).isEqualByComparingTo("100.00");
        assertThat(s2ReadA.get()).isEqualByComparingTo("100.00");
        // The WRONG result, asserted on purpose: correct would be A=20.00, B=130.00.
        // Session 1's debit and credit were both overwritten: the lost update.
        assertThat(db.balance("A")).isEqualByComparingTo("50.00");
        assertThat(db.balance("B")).isEqualByComparingTo("100.00");
    }

    @Test
    void repeatableReadFailsTheSecondWriter() throws Exception {
        AtomicReference<SQLException> s2Failure = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> {
                c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                Transfers.readBalance(c, "A");
            });
            s2.step(c -> {
                c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                Transfers.readBalance(c, "A");
            });
            s1.step(c -> {
                Transfers.writeBalance(c, "A", new BigDecimal("70.00"));
                c.commit();
            });
            s2.step(c -> {
                try {
                    Transfers.writeBalance(c, "A", new BigDecimal("50.00"));
                    c.commit();
                } catch (SQLException e) {
                    s2Failure.set(e);
                    c.rollback();
                }
            });
        });
        assertThat(s2Failure.get() != null).isTrue();
        assertThat(s2Failure.get().getSQLState()).isEqualTo("40001");
        // A keeps session 1's write.
        assertThat(db.balance("A")).isEqualByComparingTo("70.00");
    }

    @Test
    void pessimisticLockBlocksTheSecondSession() throws Exception {
        AtomicReference<Future<?>> s2Waiting = new AtomicReference<>();
        AtomicReference<BigDecimal> s2Read = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> Transfers.lockAndRead(c, "A"));
            s2Waiting.set(s2.stepAsync(c -> s2Read.set(Transfers.lockAndRead(c, "A"))));
            Thread.sleep(300);
            // still blocked on session 1's row lock after 300 ms
            assertThat(s2Waiting.get().isDone()).isFalse();
            s1.step(c -> c.commit());
            s2Waiting.get().get(10, TimeUnit.SECONDS);
        });
        assertThat(s2Read.get()).isEqualByComparingTo("100.00");
    }

    @Test
    void pessimisticLockReadsTheCommittedValueAfterWaiting() throws Exception {
        AtomicReference<Future<?>> s2Waiting = new AtomicReference<>();
        AtomicReference<BigDecimal> s2Read = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> Transfers.lockAndRead(c, "A"));
            s2Waiting.set(s2.stepAsync(c -> s2Read.set(Transfers.lockAndRead(c, "A"))));
            Thread.sleep(300);
            assertThat(s2Waiting.get().isDone()).isFalse();
            s1.step(c -> {
                Transfers.writeBalance(c, "A", new BigDecimal("70.00"));
                c.commit();
            });
            s2Waiting.get().get(10, TimeUnit.SECONDS);
        });
        // session 2 waited, then saw the committed 70, not the stale 100
        assertThat(s2Read.get()).isEqualByComparingTo("70.00");
    }

    @Test
    void oppositeLockOrderDeadlocks() throws Exception {
        AtomicReference<Future<?>> s1SecondLock = new AtomicReference<>();
        AtomicReference<Future<?>> s2SecondLock = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> Transfers.lockAndRead(c, "A"));
            s2.step(c -> Transfers.lockAndRead(c, "B"));
            s1SecondLock.set(s1.stepAsync(c -> Transfers.lockAndRead(c, "B")));
            s2SecondLock.set(s2.stepAsync(c -> Transfers.lockAndRead(c, "A")));
            // H2 detects the deadlock quickly and fails one side; the other may
            // then proceed or time out on LOCK_TIMEOUT. Either way the database
            // must fail at least one side: neither ordering can simply succeed.
            int failures = 0;
            for (Future<?> f : new Future<?>[]{s1SecondLock.get(), s2SecondLock.get()}) {
                try {
                    f.get(15, TimeUnit.SECONDS);
                } catch (Exception e) {
                    failures++;
                }
            }
            assertThat(failures >= 1).isTrue();
        });
    }

    @Test
    void optimisticSecondWriterMatchesZeroRows() throws Exception {
        AtomicReference<Transfers.Versioned> s1Version = new AtomicReference<>();
        AtomicReference<Transfers.Versioned> s2Version = new AtomicReference<>();
        AtomicReference<Boolean> s2Wrote = new AtomicReference<>();
        TwoSessions.run(db, (s1, s2) -> {
            s1.step(c -> s1Version.set(Transfers.readVersioned(c, "A")));
            s2.step(c -> s2Version.set(Transfers.readVersioned(c, "A")));
            s1.step(c -> {
                boolean ok = Transfers.writeIfVersion(c, "A", new BigDecimal("70.00"), s1Version.get().version());
                assertThat(ok).isTrue();
                c.commit();
            });
            s2.step(c -> {
                s2Wrote.set(Transfers.writeIfVersion(c, "A", new BigDecimal("50.00"), s2Version.get().version()));
                c.rollback();
            });
        });
        // session 2's version was stale by the time it wrote: 0 rows matched
        assertThat(s2Wrote.get()).isFalse();
        assertThat(db.balance("A")).isEqualByComparingTo("70.00");
    }

    @Test
    void optimisticTransferBumpsVersionOfBothRows() throws Exception {
        transfers.transferOptimistic("A", "B", new BigDecimal("10.00"));
        transfers.transferOptimistic("A", "B", new BigDecimal("10.00"));
        try (Connection c = db.connect()) {
            assertThat(Transfers.readVersioned(c, "A").version()).isEqualTo(2);
            assertThat(Transfers.readVersioned(c, "B").version()).isEqualTo(2);
        }
        assertThat(db.balance("A")).isEqualByComparingTo("80.00");
        assertThat(db.balance("B")).isEqualByComparingTo("70.00");
    }

    @Test
    void lockAndReadRejectsUnknownAccount() throws Exception {
        TwoSessions.run(db, (s1, s2) -> s1.step(c -> {
            try {
                Transfers.lockAndRead(c, "ZZZ");
                throw new AssertionError("expected no-such-account");
            } catch (IllegalArgumentException e) {
                assertThat(e).hasMessageContaining("no such account: ZZZ");
            }
        }));
    }

    @Test
    void oneStatementGuardLeavesBothSidesUnchangedOnInsufficientFunds() {
        try {
            transfers.transferOneStatement("A", "B", new BigDecimal("100.01"));
            throw new AssertionError("expected InsufficientFundsException");
        } catch (InsufficientFundsException expected) {
            // the single guarded UPDATE matched 0 rows, and the credit never ran
        }
        assertThat(db.balance("A")).isEqualByComparingTo("100.00");
        assertThat(db.balance("B")).isEqualByComparingTo("50.00");
    }
}
