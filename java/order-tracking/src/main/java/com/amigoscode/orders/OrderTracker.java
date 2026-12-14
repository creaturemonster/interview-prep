package com.amigoscode.orders;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class OrderTracker {

    private final Clock clock;
    private final ConcurrentHashMap<String, Order> orders = new ConcurrentHashMap<>();
    private final RecentOrders recentOrders = new RecentOrders();
    private final DeliveryTimes deliveryTimes;

    public OrderTracker(Clock clock) {
        this(clock, 100);
    }

    public OrderTracker(Clock clock, int averageOverLastN) {
        this.clock = Objects.requireNonNull(clock, "clock");
        if (averageOverLastN <= 0) throw new IllegalArgumentException("averageOverLastN must be positive");
        this.deliveryTimes = new DeliveryTimes(averageOverLastN);
    }

    public ApplyResult apply(OrderEvent event) {
        Objects.requireNonNull(event, "event");
        boolean[] created = {false};
        Order order = orders.computeIfAbsent(event.orderId(), id -> {
            created[0] = true;
            return new Order(event.order());
        });
        if (created[0]) {
            recentOrders.add(event.order());
        }
        ApplyResult result = order.handle(event);
        if (result instanceof ApplyResult.Applied applied && applied.state() == OrderState.DELIVERED) {
            deliveryTimes.record(Duration.between(event.order().placedAt(), event.occurredAt()));
        }
        return result;
    }

    public Optional<OrderState> stateOf(String orderId) {
        Order order = orders.get(orderId);
        return order == null ? Optional.empty() : Optional.ofNullable(order.state());
    }

    public Map<String, Long> lateOrdersPerZone() {
        var now = clock.instant();
        Map<String, Long> result = new HashMap<>();
        for (Order order : orders.values()) {
            if (order.isLateOpen(now)) {
                result.merge(order.details().zoneId(), 1L, Long::sum);
            }
        }
        return result;
    }

    public long lateDeliveriesInLast(Duration window) {
        Objects.requireNonNull(window, "window");
        if (window.isZero() || window.isNegative()) throw new IllegalArgumentException("window must be positive");
        var now = clock.instant();
        var from = now.minus(window);
        long count = 0;
        for (Order order : orders.values()) {
            if (order.isLateDeliveryIn(from, now)) count++;
        }
        return count;
    }

    public List<RestaurantCount> topRestaurants(int k) {
        if (k <= 0) throw new IllegalArgumentException("k must be positive");
        return recentOrders.top(k, clock.instant());
    }

    public Optional<Duration> averageDeliveryTime() {
        return deliveryTimes.average();
    }
}
