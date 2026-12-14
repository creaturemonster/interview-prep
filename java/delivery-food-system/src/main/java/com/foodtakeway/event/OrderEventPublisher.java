package com.foodtakeway.event;

import com.foodtakeway.domain.Order;

/** Publishes order lifecycle events. The Kafka implementation is the production one. */
public interface OrderEventPublisher {

    void publishOrderPlaced(Order order);

    void publishOrderProcessed(Order order);
}
