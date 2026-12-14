package com.amigoscode.orderapi.order;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Everything behind the controller, backed by in-memory {@link ConcurrentHashMap} stores.
 *
 * <p>Updates and cancels go through {@code computeIfPresent}, so an update racing a cancel is
 * applied atomically: either the update lands first and the cancel keeps it, or the cancel wins
 * and the update fails with a conflict. A cancelled order is never changed by an update.
 */
@Service
public class OrderService {

    /** Idempotency keys are scoped to the customer: the same key under another customer is its own. */
    private record ScopedKey(String customerId, String key) {
    }

    /** What a key was first used with, and which order it created. The order itself is re-read
     *  from the store on a replay, so a replay after a cancel returns the cancelled order. */
    private record IdempotentEntry(CreateOrderRequest request, UUID orderId) {
    }

    private final Clock clock;
    private final ConcurrentHashMap<UUID, Order> orders = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ScopedKey, IdempotentEntry> idempotentOrders = new ConcurrentHashMap<>();

    public OrderService(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public Order place(CreateOrderRequest request) {
        return createOrder(request);
    }

    public Placement place(CreateOrderRequest request, String idempotencyKey) {
        if (idempotencyKey == null) {
            return new Placement(place(request), false);
        }
        Objects.requireNonNull(request, "request");
        ScopedKey scoped = new ScopedKey(request.customerId(), idempotencyKey);
        // computeIfAbsent runs the creation at most once per scoped key, even under a retry
        // storm: only the caller whose mapping function actually ran is the non-replay.
        AtomicBoolean created = new AtomicBoolean(false);
        IdempotentEntry entry = idempotentOrders.computeIfAbsent(scoped, key -> {
            Order order = createOrder(request);
            created.set(true);
            return new IdempotentEntry(snapshot(request), order.id());
        });
        if (created.get()) {
            return new Placement(get(entry.orderId()), false);
        }
        if (!entry.request().equals(snapshot(request))) {
            throw new IdempotencyConflictException(idempotencyKey);
        }
        return new Placement(get(entry.orderId()), true);
    }

    public Order get(UUID id) {
        Order order = orders.get(id);
        if (order == null) {
            throw new OrderNotFoundException(id);
        }
        return order;
    }

    public OrderPage listForCustomer(String customerId, int page, int size) {
        // Newest first; orders created in the same instant are ordered by id (ascending),
        // so the order is fixed and pages never overlap.
        List<Order> mine = orders.values().stream()
                .filter(order -> order.customerId().equals(customerId))
                .sorted(Comparator.comparing(Order::createdAt).reversed()
                        .thenComparing(Order::id))
                .toList();
        long total = mine.size();
        int totalPages = size > 0 ? (int) ((total + size - 1) / size) : 0;
        long offset = (long) page * size; // long maths: page * size must not overflow
        List<Order> slice = offset >= total
                ? List.of()
                : mine.subList((int) offset, (int) Math.min(offset + size, total));
        return new OrderPage(List.copyOf(slice), page, size, total, totalPages);
    }

    public Order updateItems(UUID id, UpdateOrderItemsRequest request) {
        Objects.requireNonNull(request, "request");
        if (!orders.containsKey(id)) {
            throw new OrderNotFoundException(id);
        }
        AtomicReference<Order> updated = new AtomicReference<>();
        orders.computeIfPresent(id, (key, existing) -> {
            if (existing.status() != OrderStatus.CREATED) {
                throw new OrderNotModifiableException(id);
            }
            List<OrderItem> items = toItems(request.items());
            Order next = new Order(existing.id(), existing.customerId(), existing.restaurantId(),
                    items, existing.status(), totalCents(items), existing.createdAt());
            updated.set(next);
            return next;
        });
        Order result = updated.get();
        if (result == null) { // the order vanished between the check and the update
            throw new OrderNotFoundException(id);
        }
        return result;
    }

    public Order cancel(UUID id) {
        if (!orders.containsKey(id)) {
            throw new OrderNotFoundException(id);
        }
        AtomicReference<Order> cancelled = new AtomicReference<>();
        orders.computeIfPresent(id, (key, existing) -> {
            // Cancelling again is harmless: an already cancelled order is returned unchanged.
            Order next = existing.status() == OrderStatus.CANCELLED
                    ? existing
                    : new Order(existing.id(), existing.customerId(), existing.restaurantId(),
                            existing.items(), OrderStatus.CANCELLED, existing.totalCents(),
                            existing.createdAt());
            cancelled.set(next);
            return next;
        });
        Order result = cancelled.get();
        if (result == null) {
            throw new OrderNotFoundException(id);
        }
        return result;
    }

    private Order createOrder(CreateOrderRequest request) {
        Objects.requireNonNull(request, "request");
        List<OrderItem> items = toItems(request.items());
        Order order = new Order(UUID.randomUUID(), request.customerId(), request.restaurantId(),
                items, OrderStatus.CREATED, totalCents(items), clock.instant());
        orders.put(order.id(), order);
        return order;
    }

    /** A defensive, immutable copy of the request, so later caller mutations cannot leak in. */
    private static CreateOrderRequest snapshot(CreateOrderRequest request) {
        return new CreateOrderRequest(request.customerId(), request.restaurantId(),
                request.items() == null ? null : List.copyOf(request.items()));
    }

    private static List<OrderItem> toItems(List<OrderItemRequest> requested) {
        Objects.requireNonNull(requested, "items");
        return List.copyOf(requested.stream()
                .map(item -> {
                    Objects.requireNonNull(item, "item");
                    return new OrderItem(item.name(), item.quantity(), item.priceCents());
                })
                .toList());
    }

    /** Exact arithmetic: an overflowing total fails loudly instead of wrapping round. */
    private static long totalCents(List<OrderItem> items) {
        long total = 0;
        for (OrderItem item : items) {
            total = Math.addExact(total, Math.multiplyExact((long) item.quantity(), item.priceCents()));
        }
        return total;
    }
}
