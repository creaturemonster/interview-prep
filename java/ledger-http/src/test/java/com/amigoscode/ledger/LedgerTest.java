package com.amigoscode.ledger;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Direct tests of the ledger rules the HTTP layer relies on. */
class LedgerTest {

    @Test
    void openRejectsDuplicatesNegativesAndBlankIds() {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("10"));
        assertThatThrownBy(() -> ledger.open("A", new BigDecimal("1")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.open("B", new BigDecimal("-1")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.open(" ", new BigDecimal("1")))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void balanceOfUnknownAccountThrowsNotFound() {
        assertThatThrownBy(() -> new Ledger().balance("nope"))
            .isInstanceOf(AccountNotFoundException.class)
            .hasMessageContaining("nope");
    }

    @Test
    void transferValidatesIdsAmountAndFunds() {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("20"));
        ledger.open("B", BigDecimal.ZERO);
        assertThatThrownBy(() -> ledger.transfer(null, "B", BigDecimal.ONE))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.transfer("A", "B", BigDecimal.ZERO))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.transfer("A", "A", BigDecimal.ONE))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.transfer("A", "B", new BigDecimal("21")))
            .isInstanceOf(InsufficientFundsException.class);
        ledger.transfer("A", "B", new BigDecimal("5"));
        assertThat(ledger.balance("A")).isEqualByComparingTo("15");
        assertThat(ledger.balance("B")).isEqualByComparingTo("5");
    }

    @Test
    void depositAndWithdrawFollowTheSameRules() {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("10"));
        ledger.deposit("A", new BigDecimal("5"));
        ledger.withdraw("A", new BigDecimal("3"));
        assertThat(ledger.balance("A")).isEqualByComparingTo("12");
        assertThatThrownBy(() -> ledger.withdraw("A", new BigDecimal("99")))
            .isInstanceOf(InsufficientFundsException.class);
    }

    @Test
    void keyedTransferRemembersOnlyRealAttempts() {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("10"));
        ledger.open("B", BigDecimal.ZERO);

        TransferReceipt failed = ledger.transfer("k1", "A", "B", new BigDecimal("30"));
        assertThat(failed.succeeded()).isFalse();
        ledger.deposit("A", new BigDecimal("100"));
        assertThat(ledger.transfer("k1", "A", "B", new BigDecimal("30")).succeeded()).isFalse();
        assertThat(ledger.balance("B")).isEqualByComparingTo("0");

        assertThatThrownBy(() -> ledger.transfer("k2", "A", "Z", BigDecimal.ONE))
            .isInstanceOf(AccountNotFoundException.class);
        ledger.open("Z", BigDecimal.ZERO);
        assertThat(ledger.transfer("k2", "A", "Z", BigDecimal.ONE).succeeded()).isTrue();
    }

    @Test
    void concurrentKeyedRetriesMoveMoneyOnce() throws Exception {
        Ledger ledger = new Ledger();
        ledger.open("A", new BigDecimal("100"));
        ledger.open("B", BigDecimal.ZERO);
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                go.await();
                ledger.transfer("same-key", "A", "B", new BigDecimal("30"));
                return null;
            });
        }
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        assertThat(ledger.balance("A")).isEqualByComparingTo("70");
        assertThat(ledger.balance("B")).isEqualByComparingTo("30");
    }
}
