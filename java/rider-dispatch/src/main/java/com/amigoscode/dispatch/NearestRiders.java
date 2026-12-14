package com.amigoscode.dispatch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/** Story 1: the K closest available riders to a restaurant, closest first. */
public final class NearestRiders {

    private NearestRiders() {
    }

    private record Scored(Rider rider, double distanceKm) {
    }

    // One ordering for heap eviction and final sort alike: distance, then rider id.
    // If the heap only saw distance, equal-distance eviction would depend on arrival order.
    private static final Comparator<Scored> ORDER =
            Comparator.comparingDouble(Scored::distanceKm).thenComparing(s -> s.rider().id());

    /**
     * Up to {@code k} riders accepted by {@code isAvailable}, closest first.
     * Bounded max-heap of the best k seen so far: O(n log k) time, O(k) extra space.
     * The heap is never pre-sized from k, so k=Integer.MAX_VALUE is safe; it grows
     * only with riders actually offered.
     */
    public static List<Rider> find(Collection<Rider> riders, Location restaurant, int k,
                                   Predicate<Rider> isAvailable) {
        Objects.requireNonNull(riders, "riders");
        Objects.requireNonNull(restaurant, "restaurant");
        Objects.requireNonNull(isAvailable, "isAvailable");
        if (k < 0) {
            throw new IllegalArgumentException("k must not be negative: " + k);
        }
        if (k == 0) {
            return List.of();
        }
        PriorityQueue<Scored> kept = new PriorityQueue<>(ORDER.reversed());
        for (Rider rider : riders) {
            if (!isAvailable.test(rider)) {
                continue;
            }
            Scored scored = new Scored(rider, restaurant.distanceKmTo(rider.location()));
            if (kept.size() < k) {
                kept.offer(scored);
            } else if (ORDER.compare(scored, kept.peek()) < 0) {
                kept.poll();
                kept.offer(scored);
            }
        }
        List<Scored> survivors = new ArrayList<>(kept);
        survivors.sort(ORDER);
        return survivors.stream().map(Scored::rider).toList();
    }
}
