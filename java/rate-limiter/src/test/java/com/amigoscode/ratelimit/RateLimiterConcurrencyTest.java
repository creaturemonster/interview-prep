package com.amigoscode.ratelimit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/** Story 4: many threads, same client — exactly the bucket size may pass. */
class RateLimiterConcurrencyTest {

    private static final Clock FROZEN =
            Clock.fixed(Instant.parse("2026-09-19T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void thousandContendedCallsAdmitExactlyFifty() throws Exception {
        RateLimiter limiter = new RateLimiter(50, 0, FROZEN);
        long admitted = runConcurrently(8, () -> {
            long mine = 0;
            for (int i = 0; i < 125; i++) {
                if (limiter.tryAcquire("alice")) mine++;
            }
            return mine;
        });
        assertThat(admitted).isEqualTo(50);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void eightFirstCallsForOneNewClientAdmitExactlyOne() throws Exception {
        RateLimiter limiter = new RateLimiter(1, 0, FROZEN);
        long admitted = runConcurrently(8, () -> limiter.tryAcquire("fresh") ? 1L : 0L);
        assertThat(admitted).isEqualTo(1); // two buckets would admit two
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void tightLoopHammeringAdmitsExactlyBucketSize() throws Exception {
        RateLimiter limiter = new RateLimiter(100_000, 0, FROZEN);
        long admitted = runConcurrently(8, () -> {
            long mine = 0;
            for (int i = 0; i < 25_000; i++) {
                if (limiter.tryAcquire("alice")) mine++;
            }
            return mine;
        });
        assertThat(admitted).isEqualTo(100_000);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void manyNewClientsAtOnceGetExactlyOneBucketEach() throws Exception {
        RateLimiter limiter = new RateLimiter(1, 0, FROZEN);
        long admitted = runConcurrently(8, () -> {
            long mine = 0;
            for (int i = 0; i < 10_000; i++) {
                if (limiter.tryAcquire("client-" + i)) mine++;
            }
            return mine;
        });
        assertThat(admitted).isEqualTo(10_000);
    }

    /** Releases {@code threads} copies of the task at the same instant and sums their results. */
    private static long runConcurrently(int threads, Supplier<Long> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Long>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.get();
                }));
            }
            ready.await();
            go.countDown();
            long total = 0;
            for (Future<Long> f : futures) {
                total += f.get();
            }
            return total;
        } finally {
            pool.shutdownNow();
        }
    }
}
