package com.amigoscode.ledger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Story 4: the idempotency-key extension. */
class LedgerIdempotencyTest {

    private Ledger ledger;

    @BeforeEach
    void freshLedger() {
        ledger = new Ledger();
        ledger.open("A", new BigDecimal("100.00"));
        ledger.open("B", BigDecimal.ZERO);
    }

    @Test
    void replayReturnsTheFirstReceiptAndMovesMoneyOnce() {
        TransferReceipt first = ledger.transfer("pay-1", "A", "B", new BigDecimal("40.00"));
        TransferReceipt second = ledger.transfer("pay-1", "A", "B", new BigDecimal("40.00"));

        assertThat(first.succeeded()).isTrue();
        assertThat(second).isEqualTo(first);
        assertThat(ledger.balance("A")).isEqualByComparingTo("60.00");
        assertThat(ledger.balance("B")).isEqualByComparingTo("40.00");
    }

    @Test
    void differentKeysAreDifferentTransfers() {
        ledger.transfer("pay-1", "A", "B", BigDecimal.TEN);
        ledger.transfer("pay-2", "A", "B", BigDecimal.TEN);
        assertThat(ledger.balance("B")).isEqualByComparingTo("20");
    }

    @Test
    void insufficientFundsReturnsAFailedReceiptAndIsRemembered() {
        TransferReceipt first = ledger.transfer("pay-big", "A", "B", new BigDecimal("500.00"));
        assertThat(first.succeeded()).isFalse();

        ledger.deposit("A", new BigDecimal("1000.00")); // even after topping up...
        TransferReceipt replay = ledger.transfer("pay-big", "A", "B", new BigDecimal("500.00"));
        assertThat(replay).isEqualTo(first);             // ...the original outcome stands
        assertThat(ledger.balance("B")).isEqualByComparingTo("0");
    }

    @Test
    void badRequestsThrowAndLeaveTheKeyUsable() {
        assertThatThrownBy(() -> ledger.transfer("pay-x", "A", "missing", BigDecimal.ONE))
                .isInstanceOf(AccountNotFoundException.class);
        assertThatThrownBy(() -> ledger.transfer("pay-x", "A", "B", BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.transfer("pay-x", "A", "A", BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);

        TransferReceipt fixed = ledger.transfer("pay-x", "A", "B", new BigDecimal("25.00"));
        assertThat(fixed.succeeded()).isTrue();
        assertThat(ledger.balance("B")).isEqualByComparingTo("25.00");
    }

    @Test
    void missingOrBlankKeyIsRejected() {
        assertThatThrownBy(() -> ledger.transfer(null, "A", "B", BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.transfer("   ", "A", "B", BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ledger.balance("A")).isEqualByComparingTo("100.00");
    }

    @Test
    void racingReplaysOfOneKeyMoveMoneyExactlyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<TransferReceipt>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(pool.submit(() -> {
                gate.await();
                return ledger.transfer("pay-race", "A", "B", new BigDecimal("10.00"));
            }));
        }
        gate.countDown();
        for (Future<TransferReceipt> call : calls) {
            assertThat(call.get().succeeded()).isTrue();
        }
        pool.shutdown();

        assertThat(ledger.balance("A")).isEqualByComparingTo("90.00");
        assertThat(ledger.balance("B")).isEqualByComparingTo("10.00");
    }

    @Test
    void manyKeysRacedInParallelEachMoveMoneyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int k = 0; k < 50; k++) {
            String key = "batch-" + k;
            CountDownLatch gate = new CountDownLatch(1);
            List<Future<TransferReceipt>> calls = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                calls.add(pool.submit(() -> {
                    gate.await();
                    return ledger.transfer(key, "A", "B", BigDecimal.ONE);
                }));
            }
            gate.countDown();
            for (Future<TransferReceipt> call : calls) {
                assertThat(call.get().succeeded()).isTrue();
            }
        }
        pool.shutdown();

        assertThat(ledger.balance("A")).isEqualByComparingTo("50.00");
        assertThat(ledger.balance("B")).isEqualByComparingTo("50.00");
    }
}
