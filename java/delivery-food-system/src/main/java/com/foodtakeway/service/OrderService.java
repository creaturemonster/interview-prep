package com.foodtakeway.service;

import com.foodtakeway.domain.Order;
import com.foodtakeway.dto.OrderRequest;

import java.util.Optional;

public interface OrderService {

    /** Persists a new order as unprocessed and publishes the placed event. Returns immediately. */
    Order placeOrder(OrderRequest request);

    Optional<Order> findOrder(String orderId);

    /**
     * Processes one order (discount, long-running work, mark processed, publish the
     * processed event). Called asynchronously by the Kafka listener. Idempotent:
     * an order that is already processed is left alone.
     */
    void processOrder(String orderId);
}
