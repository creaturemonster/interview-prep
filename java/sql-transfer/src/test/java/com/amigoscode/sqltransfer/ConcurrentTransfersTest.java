package com.amigoscode.sqltransfer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Four real threads moving money in both directions at once. Each thread sends the
 * same total each way, so a correct variant ends exactly where it started and the
 * total across both accounts never changes.
 */
class ConcurrentTransfersTest {

    Database db;
    Transfers transfers;

    @BeforeEach
    void setUp() {
        db = new Database();
        db.createAccount("A", new BigDecimal("1000.00"));
        db.createAccount("B", new BigDecimal("1000.00"));
        transfers = new Transfers(db);
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    private void runBothDirections(BiConsumer<String, String> transfer) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                futures.add(pool.submit(() -> {
                    for (int i = 0; i < 25; i++) {
                        transfer.accept("A", "B");
                        transfer.accept("B", "A");
                    }
                    return null;
                }));
            }
            for (Future<?> f : futures) {
                f.get(120, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(db.balance("A")).isEqualByComparingTo("1000.00");
        assertThat(db.balance("B")).isEqualByComparingTo("1000.00");
        assertThat(db.balance("A").add(db.balance("B"))).isEqualByComparingTo("2000.00");
    }

    @Test
    void pessimisticTransfersConserveMoney() throws Exception {
        runBothDirections((f, t) -> transfers.transferPessimistic(f, t, new BigDecimal("1.00")));
    }

    @Test
    void optimisticTransfersConserveMoney() throws Exception {
        runBothDirections((f, t) -> transfers.transferOptimistic(f, t, new BigDecimal("1.00")));
    }

    @Test
    void oneStatementTransfersConserveMoney() throws Exception {
        runBothDirections((f, t) -> transfers.transferOneStatement(f, t, new BigDecimal("1.00")));
    }
}
