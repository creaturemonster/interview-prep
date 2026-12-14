package com.foodtakeway.event;

import com.foodtakeway.domain.Order;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class KafkaOrderEventPublisher implements OrderEventPublisher {

    public static final String ORDER_PLACED_TOPIC = "order-placed";
    public static final String ORDER_PROCESSED_TOPIC = "order-processed";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaOrderEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishOrderPlaced(Order order) {
        OrderPlacedEvent event = new OrderPlacedEvent(order.getOrderId(), order.getUserEmail(), order.getAmount());
        kafkaTemplate.send(ORDER_PLACED_TOPIC, order.getOrderId(), event);
        log.info("Event dispatched: OrderPlaced -> {}", order.getOrderId());
    }

    @Override
    public void publishOrderProcessed(Order order) {
        OrderProcessedEvent event = new OrderProcessedEvent(
                order.getOrderId(), order.getUserEmail(), order.getAmount(), "PROCESSED");
        kafkaTemplate.send(ORDER_PROCESSED_TOPIC, order.getOrderId(), event);
        log.info("Event dispatched: OrderProcessed -> {}", order.getOrderId());
    }
}
