package com.amigoscode.orderapi.order;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Service-level tests for stories 1, 2 and 4, without HTTP. */
class OrderServiceTest {

    private final OrderService orders = new OrderService(
            Clock.fixed(Instant.parse("2026-09-30T12:00:00Z"), ZoneOffset.UTC));

    static CreateOrderRequest request(String customer, int quantity) {
        return new CreateOrderRequest(customer, "rest-42",
                List.of(new OrderItemRequest("Pizza", quantity, 950L)));
    }

    @Test
    void computesTheTotalAndFreezesTheItems() {
        List<OrderItemRequest> items = new ArrayList<>(List.of(new OrderItemRequest("Pizza", 2, 950L)));
        Order placed = orders.place(new CreateOrderRequest("c-1", "rest-42", items));
        assertThat(placed.totalCents()).isEqualTo(1900);
        assertThat(placed.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(placed.createdAt()).isEqualTo(Instant.parse("2026-09-30T12:00:00Z"));

        items.add(new OrderItemRequest("Free lunch", 1, 1L));
        assertThat(orders.get(placed.id()).items()).hasSize(1);
        assertThatThrownBy(() -> placed.items().add(new OrderItem("x", 1, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void anOverflowingTotalThrowsInsteadOfWrapping() {
        CreateOrderRequest huge = new CreateOrderRequest("c-1", "rest-42",
                List.of(new OrderItemRequest("Gold", 50, Long.MAX_VALUE / 10)));
        assertThatThrownBy(() -> orders.place(huge)).isInstanceOf(ArithmeticException.class);
        assertThat(orders.listForCustomer("c-1", 0, 10).totalElements()).isZero();
    }

    @Test
    void unknownIdsAndCancelledOrdersAreRejected() {
        assertThatThrownBy(() -> orders.get(java.util.UUID.randomUUID()))
                .isInstanceOf(OrderNotFoundException.class);
        Order placed = orders.place(request("c-2", 1));
        orders.cancel(placed.id());
        assertThatThrownBy(() -> orders.updateItems(placed.id(),
                new UpdateOrderItemsRequest(List.of(new OrderItemRequest("Salad", 1, 700L)))))
                .isInstanceOf(OrderNotModifiableException.class);
        assertThat(orders.get(placed.id()).totalCents()).isEqualTo(950);
    }

    @Test
    void idempotentPlacementReplaysConflictsAndScopesKeysToTheCustomer() {
        Placement first = orders.place(request("alice", 1), "k1");
        Placement retry = orders.place(request("alice", 1), "k1");
        assertThat(first.replayed()).isFalse();
        assertThat(retry.replayed()).isTrue();
        assertThat(retry.order().id()).isEqualTo(first.order().id());
        assertThatThrownBy(() -> orders.place(request("alice", 2), "k1"))
                .isInstanceOf(IdempotencyConflictException.class);

        Placement otherCustomer = orders.place(request("bob", 1), "k1");
        assertThat(otherCustomer.replayed()).isFalse();
        assertThat(otherCustomer.order().id()).isNotEqualTo(first.order().id());

        // A replay after a cancel returns the cancelled order, never a new one.
        orders.cancel(first.order().id());
        Placement afterCancel = orders.place(request("alice", 1), "k1");
        assertThat(afterCancel.replayed()).isTrue();
        assertThat(afterCancel.order().status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(orders.listForCustomer("alice", 0, 10).totalElements()).isEqualTo(1);
    }

    @Test
    void simultaneousPlacementsWithOneKeyCreateOneOrder() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Placement>> results = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return orders.place(request("carol", 1), "same-key");
            }));
        }
        start.countDown();
        List<Placement> placements = new ArrayList<>();
        for (Future<Placement> result : results) placements.add(result.get());
        pool.shutdown();

        assertThat(placements).extracting(p -> p.order().id())
                .containsOnly(placements.getFirst().order().id());
        assertThat(placements).filteredOn(p -> !p.replayed()).hasSize(1);
        assertThat(orders.listForCustomer("carol", 0, 10).totalElements()).isEqualTo(1);
    }

    /** Either the update lands and the cancel keeps it, or the cancel wins and the update conflicts. */
    @Test
    void anUpdateRacingACancelNeverChangesACancelledOrder() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 100; round++) {
                Order placed = orders.place(request("racer-" + round, 1));
                CountDownLatch start = new CountDownLatch(1);
                Future<String> updated = pool.submit(() -> {
                    start.await();
                    try {
                        orders.updateItems(placed.id(), new UpdateOrderItemsRequest(
                                List.of(new OrderItemRequest("Salad", 3, 700L))));
                        return "updated";
                    } catch (OrderNotModifiableException conflict) {
                        return "conflict";
                    }
                });
                Future<Order> cancelled = pool.submit(() -> {
                    start.await();
                    return orders.cancel(placed.id());
                });
                start.countDown();
                String outcome = updated.get();
                Order cancelResult = cancelled.get();
                Order finalOrder = orders.get(placed.id());
                assertThat(finalOrder.status()).isEqualTo(OrderStatus.CANCELLED);
                assertThat(finalOrder.totalCents()).isEqualTo(outcome.equals("updated") ? 2100 : 950);
                assertThat(cancelResult).isEqualTo(finalOrder);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
