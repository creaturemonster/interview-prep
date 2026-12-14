package com.foodtakeway.event;

import com.foodtakeway.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes placed events and processes orders asynchronously, so placing an
 * order never waits for the long-running processing to finish.
 */
@Component
@Slf4j
public class OrderProcessingListener {

    private final OrderService orderService;

    public OrderProcessingListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @KafkaListener(topics = KafkaOrderEventPublisher.ORDER_PLACED_TOPIC)
    public void onOrderPlaced(OrderPlacedEvent event) {
        log.info("Received OrderPlaced event: {}", event.orderId());
        orderService.processOrder(event.orderId());
    }
}
