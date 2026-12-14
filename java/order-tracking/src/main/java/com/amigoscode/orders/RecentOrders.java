package com.amigoscode.orders;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Counts orders placed in the last hour, evicting by placedAt via a min-heap. Self-synchronized. */
final class RecentOrders {
    private record Entry(Instant placedAt, String restaurantId) {}
    private static final Duration WINDOW = Duration.ofHours(1);

    private final PriorityQueue<Entry> heap = new PriorityQueue<>(Comparator.comparing(Entry::placedAt));
    private final Map<String, Long> counts = new HashMap<>();

    synchronized void add(OrderDetails details) {
        heap.add(new Entry(details.placedAt(), details.restaurantId()));
        counts.merge(details.restaurantId(), 1L, Long::sum);
    }

    synchronized List<RestaurantCount> top(int k, Instant now) {
        evict(now);
        List<RestaurantCount> all = new ArrayList<>();
        counts.forEach((id, n) -> { if (n > 0) all.add(new RestaurantCount(id, n)); });
        all.sort(Comparator.comparingLong(RestaurantCount::orders).reversed()
                .thenComparing(RestaurantCount::restaurantId));
        return all.size() <= k ? all : new ArrayList<>(all.subList(0, k));
    }

    private void evict(Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!heap.isEmpty() && !heap.peek().placedAt().isAfter(cutoff)) {
            Entry e = heap.poll();
            counts.compute(e.restaurantId(), (id, n) -> (n == null || n <= 1) ? null : n - 1);
        }
    }
}
