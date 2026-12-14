package com.amigoscode.orders;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** Ring of the last N delivery durations with a running sum. Self-synchronized. */
final class DeliveryTimes {
    private final int capacity;
    private final Deque<Duration> ring = new ArrayDeque<>();
    private Duration sum = Duration.ZERO;

    DeliveryTimes(int capacity) {
        this.capacity = capacity;
    }

    synchronized void record(Duration d) {
        ring.addLast(d);
        sum = sum.plus(d);
        while (ring.size() > capacity) {
            sum = sum.minus(ring.removeFirst());
        }
    }

    synchronized Optional<Duration> average() {
        if (ring.isEmpty()) return Optional.empty();
        return Optional.of(sum.dividedBy(ring.size()));
    }
}
