package com.amigoscode.orderapi.ratelimit;

import java.time.Duration;

/** The caller is over the rate limit. Mapped to 429 with a Retry-After header. */
public class RateLimitExceededException extends RuntimeException {

    private final Duration retryAfter;

    public RateLimitExceededException(Duration retryAfter) {
        super("Too many requests, retry after " + retryAfter);
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
