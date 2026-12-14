package com.amigoscode.orders;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.amigoscode.orders.OrderState.*;
import static org.assertj.core.api.Assertions.*;

class OrderTrackerTest {

    static final Instant T0 = Instant.parse("2026-09-19T18:00:00Z");
    private int ids;

    private OrderEvent ev(OrderTracker t, String oid, long seq, OrderState s) { return ev(oid, seq, s, "r1", "z1", T0, T0); }
    private OrderEvent ev(String oid, long seq, OrderState s, String r, String z, Instant placed, Instant at) {
        var d = new OrderDetails(r, z, placed, placed.plus(Duration.ofMinutes(30)));
        return new OrderEvent("e" + (++ids), oid, seq, s, at, d);
    }

    @Test void projectIsWiredUp() { assertThat(OrderTracker.class).isNotNull(); }

    @Test void happyPathMovesThroughEveryState() {
        var clock = new MutableClock(T0); var tracker = new OrderTracker(clock);
        var order = new OrderDetails("r1", "berlin-mitte", T0, T0.plus(Duration.ofMinutes(30)));
        tracker.apply(new OrderEvent("e1", "o1", 1, RECEIVED, T0, order));
        tracker.apply(new OrderEvent("e2", "o1", 2, ACCEPTED, T0, order));
        tracker.apply(new OrderEvent("e3", "o1", 3, PICKED_UP, T0, order));
        var last = tracker.apply(new OrderEvent("e4", "o1", 4, DELIVERED, T0, order));
        assertThat(last).isEqualTo(new ApplyResult.Applied(DELIVERED));
        assertThat(tracker.stateOf("o1")).contains(DELIVERED);
        assertThat(tracker.stateOf("unknown")).isEmpty();
    }

    @Test void legalMovesAreExactlyFive() {
        assertThat(OrderState.values()).allSatisfy(s -> assertThat(s.canTransitionTo(s)).isFalse());
        assertThat(RECEIVED.canTransitionTo(ACCEPTED)).isTrue();
        assertThat(RECEIVED.canTransitionTo(CANCELLED)).isTrue();
        assertThat(ACCEPTED.canTransitionTo(PICKED_UP)).isTrue();
        assertThat(ACCEPTED.canTransitionTo(CANCELLED)).isTrue();
        assertThat(PICKED_UP.canTransitionTo(DELIVERED)).isTrue();
        assertThat(PICKED_UP.canTransitionTo(CANCELLED)).isFalse();
        assertThat(DELIVERED.isTerminal()).isTrue();
        assertThat(CANCELLED.isTerminal()).isTrue();
        assertThat(RECEIVED.canReach(DELIVERED)).isTrue();
        assertThat(PICKED_UP.canReach(CANCELLED)).isFalse();
    }

    @Test void rejectedDoesNotConsumeSequence() {
        var tracker = new OrderTracker(new MutableClock(T0));
        tracker.apply(ev(tracker, "o1", 1, RECEIVED));
        var bad = ev(tracker, "o1", 2, DELIVERED); // RECEIVED cannot reach? it can reach DELIVERED via chain - use PICKED_UP->CANCELLED scenario instead
        // DELIVERED is reachable from RECEIVED, so this applies; test rejection separately below
        assertThat(bad).isNotNull();
        var t2 = new OrderTracker(new MutableClock(T0));
        t2.apply(ev(t2, "o2", 1, PICKED_UP));
        assertThat(t2.apply(ev(t2, "o2", 5, CANCELLED))).isEqualTo(new ApplyResult.Rejected(PICKED_UP, CANCELLED));
        assertThat(t2.apply(ev(t2, "o2", 5, DELIVERED))).isEqualTo(new ApplyResult.Applied(DELIVERED));
    }

    @Test void validation() {
        var d = new OrderDetails("r1", "z1", T0, T0.plus(Duration.ofMinutes(30)));
        assertThatThrownBy(() -> new OrderEvent(" ", "o1", 1, RECEIVED, T0, d)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderEvent("e", "o1", 0, RECEIVED, T0, d)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderEvent("e", "o1", 1, null, T0, d)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderDetails("", "z1", T0, T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderDetails("r1", "z1", T0, T0.minusSeconds(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> new OrderDetails("r1", "z1", T0, T0)).doesNotThrowAnyException();
        var tracker = new OrderTracker(new MutableClock(T0));
        assertThatThrownBy(() -> tracker.apply(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderTracker(null)).isInstanceOf(NullPointerException.class);
    }

    @Test void duplicateFirstEvenForRejectedAndStale() {
        var tracker = new OrderTracker(new MutableClock(T0));
        tracker.apply(ev(tracker, "o1", 1, PICKED_UP));
        var rejected = ev(tracker, "o1", 2, CANCELLED);
        assertThat(tracker.apply(rejected)).isInstanceOf(ApplyResult.Rejected.class);
        assertThat(tracker.apply(rejected)).isInstanceOf(ApplyResult.Duplicate.class);
        var stale = ev(tracker, "o1", 1, RECEIVED);
        assertThat(tracker.apply(stale)).isEqualTo(new ApplyResult.Stale(1));
        assertThat(tracker.apply(stale)).isInstanceOf(ApplyResult.Duplicate.class);
        // gap accepted via canReach, missing arrives stale
        var t2 = new OrderTracker(new MutableClock(T0));
        t2.apply(ev(t2, "o9", 1, RECEIVED));
        assertThat(t2.apply(ev(t2, "o9", 3, PICKED_UP))).isEqualTo(new ApplyResult.Applied(PICKED_UP));
        assertThat(t2.apply(ev(t2, "o9", 2, ACCEPTED))).isEqualTo(new ApplyResult.Stale(3));
    }

    @Test void lateOrdersAndDeliveries() {
        var clock = new MutableClock(T0); var tracker = new OrderTracker(clock);
        tracker.apply(ev("o1", 1, RECEIVED, "r1", "z1", T0, T0));
        clock.advance(Duration.ofMinutes(30));
        assertThat(tracker.lateOrdersPerZone()).isEmpty(); // exactly at promise
        clock.advance(Duration.ofMillis(1));
        assertThat(tracker.lateOrdersPerZone()).containsEntry("z1", 1L);
        // deliver late at T0+40
        var placed = T0; var d = new OrderDetails("r1", "z1", placed, placed.plus(Duration.ofMinutes(30)));
        tracker.apply(new OrderEvent("dx", "o1", 4, DELIVERED, T0.plus(Duration.ofMinutes(40)), d));
        assertThat(tracker.lateOrdersPerZone()).isEmpty(); // terminal never late
        clock.set(T0.plus(Duration.ofMinutes(50)));
        assertThat(tracker.lateDeliveriesInLast(Duration.ofMinutes(20))).isEqualTo(1); // (30,50] includes 40
        assertThat(tracker.lateDeliveriesInLast(Duration.ofMinutes(10))).isEqualTo(0); // (40,50] excludes 40
        assertThatThrownBy(() -> tracker.lateDeliveriesInLast(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> tracker.lateDeliveriesInLast(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void topRestaurantsAndAverage() {
        var clock = new MutableClock(T0); var tracker = new OrderTracker(clock, 2);
        tracker.apply(ev("o1", 1, RECEIVED, "pizza", "z1", T0, T0));
        tracker.apply(ev("o2", 1, RECEIVED, "pizza", "z1", T0, T0));
        tracker.apply(ev("o3", 1, RECEIVED, "sushi", "z1", T0, T0));
        assertThat(tracker.topRestaurants(2)).containsExactly(new RestaurantCount("pizza", 2), new RestaurantCount("sushi", 1));
        clock.advance(Duration.ofHours(1));
        assertThat(tracker.topRestaurants(5)).isEmpty(); // exactly 1h drops
        assertThatThrownBy(() -> tracker.topRestaurants(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderTracker(clock, 0)).isInstanceOf(IllegalArgumentException.class);
        // average: deliver o1 in 20m, o2 in 40m, o3 in 60m -> last2 avg 50m
        deliver(tracker, "o1", Duration.ofMinutes(20));
        deliver(tracker, "o2", Duration.ofMinutes(40));
        deliver(tracker, "o3", Duration.ofMinutes(60));
        assertThat(tracker.averageDeliveryTime()).contains(Duration.ofMinutes(50));
    }

    private void deliver(OrderTracker tracker, String oid, Duration took) {
        var d = new OrderDetails("r1", "z1", T0, T0.plus(Duration.ofMinutes(30)));
        tracker.apply(new OrderEvent("del-" + oid + "-" + (++ids), oid, 9, DELIVERED, T0.plus(took), d));
    }

    @Test void concurrentDuplicatesTakeEffectOnce() throws Exception {
        var tracker = new OrderTracker(new MutableClock(T0));
        var d = new OrderDetails("r1", "z1", T0, T0.plus(Duration.ofMinutes(30)));
        var event = new OrderEvent("same", "o1", 1, RECEIVED, T0, d);
        int threads = 8; var pool = Executors.newFixedThreadPool(threads); var latch = new CountDownLatch(1);
        List<Future<ApplyResult>> fs = new ArrayList<>();
        for (int i = 0; i < threads; i++) fs.add(pool.submit(() -> { latch.await(); return tracker.apply(event); }));
        latch.countDown();
        long applied = 0; for (var f : fs) if (f.get() instanceof ApplyResult.Applied) applied++;
        pool.shutdown();
        assertThat(applied).isEqualTo(1);
        assertThat(tracker.topRestaurants(1)).containsExactly(new RestaurantCount("r1", 1));
    }
}
