package com.amigoscode.lb;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Round-robin selection in the order of the supplied list.
 *
 * <p>The counter is an {@link AtomicInteger} so this strategy is exactly fair even when
 * called from many threads without any balancer lock (story 5): every caller claims a
 * distinct counter value. {@link Math#floorMod(int, int)} maps the counter into range
 * even after it wraps past {@code Integer.MAX_VALUE} to negative values, where {@code %}
 * would produce a negative index.
 */
public final class RoundRobinSelection implements SelectionStrategy {

    private final AtomicInteger counter;

    public RoundRobinSelection() {
        this(0);
    }

    /** Test-visible seam: start near {@code Integer.MAX_VALUE} to exercise the wrap. */
    RoundRobinSelection(int initialCounter) {
        this.counter = new AtomicInteger(initialCounter);
    }

    @Override
    public String select(List<String> addresses) {
        if (addresses.isEmpty()) {
            throw new NoInstancesException();
        }
        int index = Math.floorMod(counter.getAndIncrement(), addresses.size());
        return addresses.get(index);
    }
}
