package com.amigoscode.orderapi.ratelimit;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Story 5: a per-key token bucket. {@code capacity} requests at once, refilled at
 * {@code refillPerSecond}, lazily from the injected {@link Clock}.
 *
 * <p>Token maths uses {@link BigDecimal}, so the wait for the next token is exact
 * (an empty bucket at 0.5 tokens per second waits exactly 2 seconds). A clock that
 * goes backwards never mints tokens: the refill watermark only ever moves forwards.
 * Each bucket is synchronized, so under contention exactly {@code capacity} calls
 * succeed — two threads never share a token.
 */
public final class RateLimiter {

    /** Whether the call may proceed, and if not, how long until it could. */
    public record Decision(boolean allowed, Duration retryAfter) {
    }

    private static final BigDecimal NANOS_PER_SECOND = BigDecimal.valueOf(1_000_000_000L);
    private static final MathContext MATH = MathContext.DECIMAL64;

    private final int capacity;
    private final BigDecimal refillPerSecond;
    private final Clock clock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int capacity, double refillPerSecond, Clock clock) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive: " + capacity);
        }
        if (!(refillPerSecond > 0) || !Double.isFinite(refillPerSecond)) {
            throw new IllegalArgumentException("refillPerSecond must be positive: " + refillPerSecond);
        }
        this.capacity = capacity;
        this.refillPerSecond = BigDecimal.valueOf(refillPerSecond);
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Decision tryAcquire(String key) {
        Objects.requireNonNull(key, "key");
        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(capacity));
        return bucket.tryAcquire(clock.instant());
    }

    private final class Bucket {
        private BigDecimal tokens;
        private Instant lastRefill; // null until the first call; only ever moves forwards

        Bucket(int capacity) {
            this.tokens = BigDecimal.valueOf(capacity);
        }

        synchronized Decision tryAcquire(Instant now) {
            refill(now);
            if (tokens.compareTo(BigDecimal.ONE) >= 0) {
                tokens = tokens.subtract(BigDecimal.ONE);
                return new Decision(true, Duration.ZERO);
            }
            BigDecimal deficit = BigDecimal.ONE.subtract(tokens);
            BigDecimal waitSeconds = deficit.divide(refillPerSecond, MATH);
            long waitNanos = waitSeconds.multiply(NANOS_PER_SECOND)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            return new Decision(false, Duration.ofNanos(waitNanos));
        }

        private void refill(Instant now) {
            if (lastRefill == null) {
                lastRefill = now;
                return;
            }
            if (now.isBefore(lastRefill)) {
                return; // a backwards clock creates no tokens and moves nothing
            }
            long elapsedNanos = Duration.between(lastRefill, now).toNanos();
            if (elapsedNanos > 0) {
                BigDecimal added = BigDecimal.valueOf(elapsedNanos)
                        .multiply(refillPerSecond, MATH)
                        .divide(NANOS_PER_SECOND, MATH);
                tokens = tokens.add(added);
                BigDecimal cap = BigDecimal.valueOf(capacity);
                if (tokens.compareTo(cap) > 0) {
                    tokens = cap;
                }
            }
            lastRefill = now;
        }
    }
}
