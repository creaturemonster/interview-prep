package com.foodtakeway.service;

import com.foodtakeway.domain.Order;
import com.foodtakeway.dto.OrderRequest;
import com.foodtakeway.event.OrderEventPublisher;
import com.foodtakeway.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final DiscountService discountService;
    private final OrderEventPublisher eventPublisher;

    public OrderServiceImpl(OrderRepository orderRepository,
                            DiscountService discountService,
                            OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.discountService = discountService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public Order placeOrder(OrderRequest request) {
        String orderId = "ORD-" + UUID.randomUUID();
        Order order = new Order(orderId, request.getAmount(), request.getUserEmail());
        Order saved = orderRepository.save(order);
        log.info("Order placed: {} Amount: {} user: {}", saved.getOrderId(), saved.getAmount(), saved.getUserEmail());
        eventPublisher.publishOrderPlaced(saved);
        return saved;
    }

    @Override
    public Optional<Order> findOrder(String orderId) {
        return orderRepository.findById(orderId);
    }

    @Override
    public synchronized void processOrder(String orderId) {
        Optional<Order> maybeOrder = orderRepository.findById(orderId);
        if (maybeOrder.isEmpty()) {
            log.warn("Processing skipped, unknown order: {}", orderId);
            return;
        }
        Order order = maybeOrder.get();
        if (order.isProcessed()) {
            log.info("Processing skipped, order already processed: {}", orderId);
            return;
        }
        order.setAmount(discountService.applyDiscount(order.getAmount()));
        order.longRunningOrderProcess();
        order.setProcessed(true);
        Order saved = orderRepository.save(order);
        log.info("Order processed: {} Final Amount: {} user: {}", saved.getOrderId(), saved.getAmount(), saved.getUserEmail());
        eventPublisher.publishOrderProcessed(saved);
    }
}
