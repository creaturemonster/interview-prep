package com.amigoscode.orders;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** Per-order mutable state. All access is synchronized on the order itself. */
final class Order {
    private final OrderDetails details;
    private final Set<String> seenEventIds = new HashSet<>();
    private OrderState state;
    private long lastSequence;
    private Instant deliveredAt;

    Order(OrderDetails details) {
        this.details = details;
    }

    synchronized ApplyResult handle(OrderEvent event) {
        if (!seenEventIds.add(event.eventId())) {
            return new ApplyResult.Duplicate();
        }
        if (event.sequence() <= lastSequence) {
            return new ApplyResult.Stale(lastSequence);
        }
        if (state != null && !state.canReach(event.state())) {
            return new ApplyResult.Rejected(state, event.state());
        }
        state = event.state();
        lastSequence = event.sequence();
        if (state == OrderState.DELIVERED) {
            deliveredAt = event.occurredAt();
        }
        return new ApplyResult.Applied(state);
    }

    synchronized OrderState state() { return state; }
    synchronized OrderDetails details() { return details; }
    synchronized Instant deliveredAt() { return deliveredAt; }

    synchronized boolean isLateOpen(Instant now) {
        return state != null && !state.isTerminal() && now.isAfter(details.promisedBy());
    }

    synchronized boolean isLateDeliveryIn(Instant fromExclusive, Instant now) {
        return deliveredAt != null
                && deliveredAt.isAfter(details.promisedBy())
                && deliveredAt.isAfter(fromExclusive)
                && !deliveredAt.isAfter(now);
    }
}
