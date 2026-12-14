package com.amigoscode.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Test clock moved by hand (forwards or backwards) instead of sleeping. */
final class MutableClock extends Clock {

    private volatile Instant current;

    MutableClock(Instant start) {
        this.current = start;
    }

    void advance(Duration by) {
        current = current.plus(by);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return current;
    }
}
