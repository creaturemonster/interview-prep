package com.amigoscode.orders;

import java.util.Set;

public enum OrderState {
    RECEIVED, ACCEPTED, PICKED_UP, DELIVERED, CANCELLED;

    public Set<OrderState> next() {
        return switch (this) {
            case RECEIVED -> Set.of(ACCEPTED, CANCELLED);
            case ACCEPTED -> Set.of(PICKED_UP, CANCELLED);
            case PICKED_UP -> Set.of(DELIVERED);
            case DELIVERED, CANCELLED -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderState target) {
        return target != null && next().contains(target);
    }

    public boolean canReach(OrderState target) {
        if (target == null) return false;
        for (OrderState step : next()) {
            if (step == target || step.canReach(target)) return true;
        }
        return false;
    }

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }
}
