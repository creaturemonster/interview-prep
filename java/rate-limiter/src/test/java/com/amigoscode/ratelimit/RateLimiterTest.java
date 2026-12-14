package com.amigoscode.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterTest {

    private MutableClock clock;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-09-19T10:00:00Z"));
    }

    @Test
    void projectIsWiredUp() {
        assertThat(RateLimiter.class).isNotNull();
    }

    @Nested
    class Story1FixedBudget {

        @Test
        void exactlyBucketSizeCallsSucceedThenAllFail() {
            RateLimiter limiter = new RateLimiter(3, 0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isFalse();
            assertThat(limiter.tryAcquire("alice")).isFalse();
        }

        @Test
        void bucketSizeMustBePositive() {
            assertThatThrownBy(() -> new RateLimiter(0, 1, clock))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RateLimiter(-3, 1, clock))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void refillRateMustNotBeNegativeNaNOrInfinite() {
            assertThatThrownBy(() -> new RateLimiter(1, -0.5, clock))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RateLimiter(1, Double.NaN, clock))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RateLimiter(1, Double.POSITIVE_INFINITY, clock))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RateLimiter(1, Double.NEGATIVE_INFINITY, clock))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void zeroRefillRateIsAllowed() {
            assertThat(new RateLimiter(1, 0, clock).tryAcquire("alice")).isTrue();
        }

        @Test
        void nullClockIsRejected() {
            assertThatThrownBy(() -> new RateLimiter(1, 1, null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void nullOrBlankClientIdIsRejected() {
            RateLimiter limiter = new RateLimiter(1, 1, clock);
            assertThatThrownBy(() -> limiter.tryAcquire(null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> limiter.tryAcquire(""))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> limiter.tryAcquire("   "))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Story2Refill {

        @Test
        void oneSecondAtOnePerSecondRefillsExactlyOne() {
            RateLimiter limiter = new RateLimiter(2, 1.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isFalse();
            clock.advance(Duration.ofSeconds(1));
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isFalse();
        }

        @Test
        void fractionalRefillNeedsAWholeToken() {
            RateLimiter limiter = new RateLimiter(2, 2.0, clock);
            limiter.tryAcquire("alice");
            limiter.tryAcquire("alice");
            clock.advance(Duration.ofMillis(400)); // 0.8 token
            assertThat(limiter.tryAcquire("alice")).isFalse();
            clock.advance(Duration.ofMillis(100)); // 1.0 token total
            assertThat(limiter.tryAcquire("alice")).isTrue();
        }

        @Test
        void refillIsCappedAtCapacityOnAnExistingBucket() {
            RateLimiter limiter = new RateLimiter(3, 100.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue(); // bucket now exists
            clock.advance(Duration.ofHours(2));
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isFalse();
        }

        @Test
        void unseenClientStartsFullHoweverLateItArrives() {
            RateLimiter limiter = new RateLimiter(2, 0.0, clock);
            clock.advance(Duration.ofDays(3));
            assertThat(limiter.tryAcquire("late")).isTrue();
            assertThat(limiter.tryAcquire("late")).isTrue();
            assertThat(limiter.tryAcquire("late")).isFalse();
        }

        @Test
        void frequentCallsDoNotDelayRefill() {
            RateLimiter limiter = new RateLimiter(1, 1.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            for (int i = 1; i <= 9; i++) {
                clock.advance(Duration.ofMillis(100));
                assertThat(limiter.tryAcquire("alice"))
                        .as("after %d ms", i * 100).isFalse();
            }
            clock.advance(Duration.ofMillis(100)); // exactly 1s since the spend
            assertThat(limiter.tryAcquire("alice")).isTrue();
        }

        @Test
        void backwardsClockMintsNothingAndTakesNothing() {
            RateLimiter limiter = new RateLimiter(2, 1.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue(); // one left
            clock.advance(Duration.ofSeconds(-5));
            assertThat(limiter.tryAcquire("alice")).isTrue(); // still there
            assertThat(limiter.tryAcquire("alice")).isFalse(); // and no more
        }

        @Test
        void rewoundSecondsAreNotCountedTwice() {
            RateLimiter limiter = new RateLimiter(1, 1.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            clock.advance(Duration.ofSeconds(-5));
            assertThat(limiter.tryAcquire("alice")).isFalse();
            clock.advance(Duration.ofSeconds(5)); // back to the original instant
            assertThat(limiter.tryAcquire("alice")).isFalse();
            clock.advance(Duration.ofSeconds(1)); // one genuinely new second
            assertThat(limiter.tryAcquire("alice")).isTrue();
        }
    }

    @Nested
    class Story3Isolation {

        @Test
        void exhaustingOneClientLeavesOthersUntouched() {
            RateLimiter limiter = new RateLimiter(1, 0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            assertThat(limiter.tryAcquire("alice")).isFalse();
            assertThat(limiter.tryAcquire("bob")).isTrue();
            assertThat(limiter.tryAcquire("bob")).isFalse();
        }

        @Test
        void clientsRefillIndependently() {
            RateLimiter limiter = new RateLimiter(1, 1.0, clock);
            assertThat(limiter.tryAcquire("alice")).isTrue();
            clock.advance(Duration.ofSeconds(1));
            assertThat(limiter.tryAcquire("bob")).isTrue(); // bob's own full bucket
            assertThat(limiter.tryAcquire("alice")).isTrue(); // alice's refilled token
            assertThat(limiter.tryAcquire("alice")).isFalse();
            assertThat(limiter.tryAcquire("bob")).isFalse();
        }
    }
}
