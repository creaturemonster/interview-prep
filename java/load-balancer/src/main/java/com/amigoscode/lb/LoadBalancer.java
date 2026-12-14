package com.amigoscode.lb;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A capacity-bounded set of instance addresses.
 *
 * <p>Addresses are held in a {@link LinkedHashSet}: uniqueness comes from the set, and
 * iteration order is registration order, which round-robin selection (story 4) needs.
 * All state-touching methods are {@code synchronized} (story 5): the critical sections
 * are tiny and contention is low, so a single intrinsic lock is the right tool; the
 * check-then-act in {@link #register} ("is it full? then add") must be atomic or two
 * threads could both pass the capacity check and overflow the balancer.
 */
public final class LoadBalancer {

    private final int capacity;
    private final SelectionStrategy strategy;
    private final Set<String> addresses = new LinkedHashSet<>();

    /** Defaults to random selection (story 3). */
    public LoadBalancer(int capacity) {
        this(capacity, new RandomSelection());
    }

    public LoadBalancer(int capacity, SelectionStrategy strategy) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive: " + capacity);
        }
        this.capacity = capacity;
        this.strategy = Objects.requireNonNull(strategy, "strategy");
    }

    public synchronized boolean register(String address) {
        Objects.requireNonNull(address, "address");
        if (addresses.size() >= capacity) {
            return false;
        }
        return addresses.add(address);
    }

    public synchronized boolean unregister(String address) {
        return addresses.remove(address);
    }

    public synchronized int size() {
        return addresses.size();
    }

    /**
     * Returns one registered address via the selection strategy.
     *
     * <p>The snapshot copy is taken under the lock so the strategy never iterates the
     * live set (no {@code ConcurrentModificationException}) and sees a consistent,
     * registration-ordered view; selection itself also runs under the lock, keeping a
     * balancer-level round-robin sequence strictly ordered.
     */
    public synchronized String get() {
        if (addresses.isEmpty()) {
            throw new NoInstancesException();
        }
        List<String> snapshot = new ArrayList<>(addresses);
        return strategy.select(snapshot);
    }
}
