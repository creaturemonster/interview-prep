package com.amigoscode.arrays;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class ZoneStats {

    private ZoneStats() {
    }

    /** Follow-up: how many of today's orders each zone received, in zone-name order. */
    public static Map<String, Long> ordersPerZone(List<Order> orders) {
        Objects.requireNonNull(orders, "orders");
        orders.forEach(o -> { Objects.requireNonNull(o, "order"); Objects.requireNonNull(o.zone(), "zone"); });
        return orders.stream().collect(Collectors.groupingBy(Order::zone, TreeMap::new, Collectors.counting()));
    }

    /** Follow-up: the zone with the most orders today; ties go to the alphabetically first zone. */
    public static Optional<String> busiestZone(List<Order> orders) {
        Map<String, Long> counts = ordersPerZone(orders);
        String best = null;
        long bestCount = -1;
        for (Map.Entry<String, Long> e : counts.entrySet()) { // TreeMap: alphabetical, strict > keeps first on ties
            if (e.getValue() > bestCount) { bestCount = e.getValue(); best = e.getKey(); }
        }
        return Optional.ofNullable(best);
    }
}
