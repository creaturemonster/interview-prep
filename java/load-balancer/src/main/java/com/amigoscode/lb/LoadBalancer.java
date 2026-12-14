package com.amigoscode.lb;

import java.util.LinkedHashSet;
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
    private final Set<String> addresses = new LinkedHashSet<>();

    public LoadBalancer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive: " + capacity);
        }
        this.capacity = capacity;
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

    public String get() {
        throw new UnsupportedOperationException("story 3");
    }
}
