package com.amigoscode.lb;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Uniform random selection. {@link ThreadLocalRandom} avoids contention on a shared Random. */
public final class RandomSelection implements SelectionStrategy {

    @Override
    public String select(List<String> addresses) {
        if (addresses.isEmpty()) {
            throw new NoInstancesException();
        }
        return addresses.get(ThreadLocalRandom.current().nextInt(addresses.size()));
    }
}
