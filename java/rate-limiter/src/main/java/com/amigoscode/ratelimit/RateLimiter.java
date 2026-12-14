package com.amigoscode.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Token-bucket rate limiter with one independent bucket per client.
 *
 * <p>Each bucket starts full, spends one token per admitted call, and earns tokens
 * back at a fixed rate. Refill is lazy: it is calculated from the time elapsed
 * since the bucket was last touched, inside the call itself, so there is no
 * background thread. Time comes from the injected {@link Clock}, which lets tests
 * move time without sleeping.
 *
 * <p>Thread safety: buckets are created atomically with
 * {@link ConcurrentMap#computeIfAbsent} (exactly one bucket per client, however
 * many threads race the first call), and each bucket serialises its own state
 * changes, so clients only ever contend with themselves.
 */
public final class RateLimiter {

    private final int capacity;
    private final double refillPerSecond;
    private final Clock clock;
    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int bucketSize, double refillPerSecond, Clock clock) {
        if (bucketSize <= 0) {
            throw new IllegalArgumentException("bucketSize must be positive: " + bucketSize);
        }
        // NaN fails every comparison (NaN < 0 is false), so finiteness must be
        // checked explicitly or NaN / infinite rates would slip through.
        if (!Double.isFinite(refillPerSecond) || refillPerSecond < 0.0) {
            throw new IllegalArgumentException(
                    "refillPerSecond must be finite and >= 0: " + refillPerSecond);
        }
        this.capacity = bucketSize;
        this.refillPerSecond = refillPerSecond;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public boolean tryAcquire(String clientId) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("clientId must not be null or blank");
        }
        Instant now = clock.instant();
        Bucket bucket = buckets.computeIfAbsent(
                clientId, id -> new Bucket(capacity, refillPerSecond, now));
        return bucket.tryAcquire(now);
    }

    /** One client's token bucket. All mutable state is guarded by this bucket's monitor. */
    private static final class Bucket {

        /**
         * Ten refills of 0.1 token sum to 0.9999999999999999 in binary floating
         * point. Admitting at 1 - EPSILON stops frequent callers from getting
         * their token one call late, without granting anything measurable.
         */
        private static final double EPSILON = 1e-9;

        private final int capacity;
        private final double refillPerSecond;
        private double tokens;
        /** High-water mark: only ever moves forward, so rewound time is never paid twice. */
        private Instant lastRefill;

        Bucket(int capacity, double refillPerSecond, Instant createdAt) {
            this.capacity = capacity;
            this.refillPerSecond = refillPerSecond;
            this.tokens = capacity; // a new client starts with a full bucket
            this.lastRefill = createdAt;
        }

        synchronized boolean tryAcquire(Instant now) {
            refill(now);
            if (tokens >= 1.0 - EPSILON) {
                tokens = Math.max(0.0, tokens - 1.0);
                return true;
            }
            return false;
        }

        private void refill(Instant now) {
            if (!now.isAfter(lastRefill)) {
                // No time passed, or the clock went backwards: mint nothing,
                // take nothing, and keep lastRefill where it was so the same
                // seconds are not counted again when the clock returns.
                return;
            }
            Duration elapsed = Duration.between(lastRefill, now);
            double earned = elapsed.toNanos() * (refillPerSecond / 1_000_000_000.0);
            tokens = Math.min(capacity, tokens + earned);
            lastRefill = now;
        }
    }
}
