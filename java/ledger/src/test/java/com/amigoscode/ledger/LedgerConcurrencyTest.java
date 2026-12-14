package com.amigoscode.ledger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Story 3. Every test is time-boxed: a deadlock never finishes on its own, so the
 * timeout is what turns "hangs forever" into a test failure.
 */
class LedgerConcurrencyTest {

    private static final int THREADS = 16;
    private static final int ROUNDS_PER_THREAD = 2_000;

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void bidirectionalTransfersConserveMoneyWithoutDeadlock() throws Exception {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("1000.00"));
        ledger.open("B", new BigDecimal("1000.00"));

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<?>> workers = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            boolean aToB = t % 2 == 0;
            workers.add(pool.submit(() -> {
                gate.await();
                for (int i = 0; i < ROUNDS_PER_THREAD; i++) {
                    try {
                        if (aToB) {
                            ledger.transfer("A", "B", BigDecimal.ONE);
                        } else {
                            ledger.transfer("B", "A", BigDecimal.ONE);
                        }
                    } catch (InsufficientFundsException drained) {
                        // Legal outcome: one side momentarily empty. Overdraft is not.
                    }
                }
                return null;
            }));
        }
        gate.countDown();
        for (Future<?> worker : workers) {
            worker.get();
        }
        pool.shutdown();

        assertThat(ledger.balance("A").add(ledger.balance("B"))).isEqualByComparingTo("2000.00");
        assertThat(ledger.balance("A").signum()).isGreaterThanOrEqualTo(0);
        assertThat(ledger.balance("B").signum()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void parallelWithdrawalsFromOneAccountNeverExceedItsBalance() throws Exception {
        Ledger ledger = new Ledger();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        // Many short rounds: a single race can slip past one round by luck.
        for (int round = 0; round < 100; round++) {
            String id = "pot-" + round;
            ledger.open(id, new BigDecimal("8.00"));
            CountDownLatch gate = new CountDownLatch(1);
            List<Future<Boolean>> attempts = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                attempts.add(pool.submit(() -> {
                    gate.await();
                    try {
                        ledger.withdraw(id, BigDecimal.ONE);
                        return true;
                    } catch (InsufficientFundsException e) {
                        return false;
                    }
                }));
            }
            gate.countDown();
            long successes = 0;
            for (Future<Boolean> attempt : attempts) {
                if (attempt.get()) {
                    successes++;
                }
            }
            assertThat(successes).as("round %s", round).isEqualTo(8);
            assertThat(ledger.balance(id)).isEqualByComparingTo("0");
        }
        pool.shutdown();
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void parallelTransfersOutOfOneAccountNeverExceedItsBalance() throws Exception {
        Ledger ledger = new Ledger();
        ledger.open("source", new BigDecimal("1000.00"));
        ledger.open("sink", BigDecimal.ZERO);

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<Integer>> workers = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            workers.add(pool.submit(() -> {
                gate.await();
                int moved = 0;
                for (int i = 0; i < 125; i++) { // 16 x 125 = 2000 attempts against 1000.00
                    try {
                        ledger.transfer("source", "sink", BigDecimal.ONE);
                        moved++;
                    } catch (InsufficientFundsException drained) {
                        // Expected once the source is empty.
                    }
                }
                return moved;
            }));
        }
        gate.countDown();
        int totalMoved = 0;
        for (Future<Integer> worker : workers) {
            totalMoved += worker.get();
        }
        pool.shutdown();

        assertThat(totalMoved).isEqualTo(1000);
        assertThat(ledger.balance("source")).isEqualByComparingTo("0");
        assertThat(ledger.balance("sink")).isEqualByComparingTo("1000.00");
    }

    /**
     * The non-serialisation proof. This thread holds account A's lock, so an A-to-B
     * transfer is forced to wait. A C-to-D transfer shares no account with it and must
     * still complete promptly. Under a single ledger-wide lock (or synchronized
     * transfer) C-to-D would queue behind the waiting A-to-B and time out here.
     */
    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void waitingForOneAccountsLockDoesNotBlockUnrelatedTransfers() throws Exception {
        Ledger ledger = new Ledger();
        for (String id : List.of("A", "B", "C", "D")) {
            ledger.open(id, new BigDecimal("100.00"));
        }

        ExecutorService pool = Executors.newFixedThreadPool(2);
        ReentrantLock lockOfA = ledger.lookup("A").lock();
        Future<?> blockedTransfer;
        lockOfA.lock();
        try {
            blockedTransfer = pool.submit(() -> {
                ledger.transfer("A", "B", BigDecimal.ONE);
                return null;
            });
            while (!lockOfA.hasQueuedThreads()) {
                Thread.onSpinWait(); // wait until A-to-B is genuinely queued on A's lock
            }
            Future<?> unrelated = pool.submit(() -> {
                ledger.transfer("C", "D", BigDecimal.ONE);
                return null;
            });
            unrelated.get(5, TimeUnit.SECONDS);
            assertThat(blockedTransfer.isDone()).as("A-to-B must still be waiting").isFalse();
        } finally {
            lockOfA.unlock();
        }
        blockedTransfer.get(5, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(ledger.balance("A")).isEqualByComparingTo("99.00");
        assertThat(ledger.balance("B")).isEqualByComparingTo("101.00");
        assertThat(ledger.balance("C")).isEqualByComparingTo("99.00");
        assertThat(ledger.balance("D")).isEqualByComparingTo("101.00");
    }
}
