package com.amigoscode.dispatch;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Stories 2 to 4: assigns each order to the nearest free, on-shift rider.
 *
 * <p>Concurrency (Task 4): a single lock guards every state change — assign,
 * complete, and the reads that observe them are synchronized on this instance.
 * That is deliberately simple and provably free of check-then-act races and of
 * the "claimed a rider, lost the order, forgot to release" leak: under the lock,
 * claiming and recording are one indivisible step. Cost: dispatch serialises,
 * which is fine at this scale; the step up is per-rider AtomicReference CAS
 * slots claimed closest-first, never locking two riders at once.
 *
 * <p>Order ids are map keys, so lookup is by value equality: an id that is an
 * equal but distinct String (from JSON or a database) completes correctly.
 */
public final class Dispatcher {

    private final Map<String, Rider> ridersById;
    private final Map<String, String> riderIdByOrderId = new HashMap<>();
    private final Set<String> busyRiderIds = new HashSet<>();
    private final ShiftSchedule schedule;
    private final Clock clock;

    public Dispatcher(Collection<Rider> riders, ShiftSchedule schedule, Clock clock) {
        Objects.requireNonNull(riders, "riders");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.clock = Objects.requireNonNull(clock, "clock");
        Map<String, Rider> byId = new LinkedHashMap<>();
        for (Rider rider : riders) {
            Objects.requireNonNull(rider, "rider");
            if (byId.putIfAbsent(rider.id(), rider) != null) {
                throw new IllegalArgumentException("duplicate rider id: " + rider.id());
            }
        }
        this.ridersById = Map.copyOf(byId);
    }

    /** Story 2: the K closest riders on shift now and not busy, closest first. */
    public synchronized List<Rider> nearestAvailable(Location restaurant, int k) {
        LocalTime now = LocalTime.now(clock);
        return NearestRiders.find(ridersById.values(), restaurant, k,
                rider -> !busyRiderIds.contains(rider.id())
                        && schedule.isOnShift(rider.id(), now));
    }

    /** Story 3: claim the nearest available rider for {@code order}. */
    public synchronized AssignmentResult assign(Order order) {
        Objects.requireNonNull(order, "order");
        if (riderIdByOrderId.containsKey(order.id())) {
            throw new IllegalStateException("order already assigned: " + order.id());
        }
        List<Rider> candidates = nearestAvailable(order.restaurant(), ridersById.size());
        if (candidates.isEmpty()) {
            return new AssignmentResult.NoRiderAvailable(order);
        }
        Rider rider = candidates.get(0);
        riderIdByOrderId.put(order.id(), rider.id());
        busyRiderIds.add(rider.id());
        return new AssignmentResult.Assigned(order, rider);
    }

    /** Frees the rider carrying {@code orderId}; false (freeing nobody) if unknown/completed. */
    public synchronized boolean complete(String orderId) {
        Objects.requireNonNull(orderId, "orderId");
        String riderId = riderIdByOrderId.remove(orderId);
        if (riderId == null) {
            return false;
        }
        busyRiderIds.remove(riderId);
        return true;
    }

    /** The rider currently carrying {@code orderId}, if any. */
    public synchronized Optional<Rider> riderFor(String orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return Optional.ofNullable(riderIdByOrderId.get(orderId)).map(ridersById::get);
    }

    public synchronized boolean isBusy(String riderId) {
        if (!ridersById.containsKey(riderId)) {
            throw new IllegalArgumentException("unknown rider: " + riderId);
        }
        return busyRiderIds.contains(riderId);
    }
}
