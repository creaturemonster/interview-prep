package com.amigoscode.orderapi.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Story 5 unit tests: time only ever moves when the test moves the injected clock. */
class RateLimiterTest {

    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final MutableClock clock = new MutableClock(Instant.parse("2026-09-30T12:00:00Z"));

    @Test
    void allowsCapacityThenRejectsWithTheExactWait() {
        RateLimiter limiter = new RateLimiter(2, 0.5, clock);
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        RateLimiter.Decision rejected = limiter.tryAcquire("alice");
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfter()).isEqualTo(Duration.ofSeconds(2));
        assertThat(limiter.tryAcquire("bob").allowed()).isTrue(); // keys are independent
    }

    @Test
    void refillsOverTimeButNeverBeyondCapacity() {
        RateLimiter limiter = new RateLimiter(2, 1.0, clock);
        limiter.tryAcquire("alice");
        limiter.tryAcquire("alice");
        clock.advance(Duration.ofMillis(500));
        assertThat(limiter.tryAcquire("alice").retryAfter()).isEqualTo(Duration.ofMillis(500));
        clock.advance(Duration.ofMillis(500));
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        clock.advance(Duration.ofHours(1));
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        assertThat(limiter.tryAcquire("alice").allowed()).isFalse();
    }

    @Test
    void aBackwardsClockMintsNoTokens() {
        RateLimiter limiter = new RateLimiter(1, 1.0, clock);
        assertThat(limiter.tryAcquire("alice").allowed()).isTrue();
        clock.advance(Duration.ofSeconds(-5));
        assertThat(limiter.tryAcquire("alice").allowed()).isFalse();
        clock.advance(Duration.ofSeconds(5)); // back to where it was: no real time passed
        assertThat(limiter.tryAcquire("alice").allowed()).isFalse();
    }

    @Test
    void rejectsBadConfiguration() {
        assertThatThrownBy(() -> new RateLimiter(0, 1, clock)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RateLimiter(1, 0, clock)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RateLimiter(1, 1, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void exactlyCapacityCallsSucceedUnderContention() throws Exception {
        RateLimiter limiter = new RateLimiter(1_000, 1.0, clock); // frozen clock: no refill
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int t = 0; t < 8; t++) {
            results.add(pool.submit(() -> {
                start.await();
                int allowed = 0;
                for (int i = 0; i < 1_000; i++) {
                    if (limiter.tryAcquire("alice").allowed()) allowed++;
                }
                return allowed;
            }));
        }
        start.countDown();
        int allowed = 0;
        for (Future<Integer> result : results) allowed += result.get();
        pool.shutdown();
        assertThat(allowed).isEqualTo(1_000);
    }
}
