package com.foodtakeway;

import com.foodtakeway.domain.Order;
import com.foodtakeway.dto.OrderRequest;
import com.foodtakeway.event.OrderEventPublisher;
import com.foodtakeway.repository.OrderRepository;
import com.foodtakeway.service.DiscountService;
import com.foodtakeway.service.OrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderEventPublisher eventPublisher;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(orderRepository, new DiscountService(100, 10), eventPublisher);
    }

    @Test
    void placeOrderSavesAnUnprocessedOrderAndPublishesThePlacedEvent() {
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Order placed = orderService.placeOrder(new OrderRequest("john@example.com", 150.0));

        assertThat(placed.getOrderId()).isNotBlank();
        assertThat(placed.getAmount()).isEqualTo(150.0);
        assertThat(placed.getUserEmail()).isEqualTo("john@example.com");
        assertThat(placed.isProcessed()).isFalse();
        verify(orderRepository).save(placed);
        verify(eventPublisher).publishOrderPlaced(placed);
        verify(eventPublisher, never()).publishOrderProcessed(any());
    }

    @Test
    void placeOrderGeneratesDistinctIds() {
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            ids.add(orderService.placeOrder(new OrderRequest("a@b.com", 10.0)).getOrderId());
        }
        assertThat(ids).hasSize(20);
    }

    @Test
    void processOrderAppliesDiscountMarksProcessedAndPublishesProcessedEvent() {
        Order order = mock(Order.class);
        when(order.getOrderId()).thenReturn("ORD-test");
        when(order.getAmount()).thenReturn(150.0);
        when(order.isProcessed()).thenReturn(false);
        when(orderRepository.findById("ORD-test")).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.processOrder("ORD-test");

        verify(order).setAmount(135.0);
        verify(order).longRunningOrderProcess();
        verify(order).setProcessed(true);
        verify(orderRepository).save(order);
        verify(eventPublisher).publishOrderProcessed(order);
    }

    @Test
    void processOrderSkipsAnAlreadyProcessedOrder() {
        Order order = mock(Order.class);
        when(order.isProcessed()).thenReturn(true);
        when(orderRepository.findById("ORD-done")).thenReturn(Optional.of(order));

        orderService.processOrder("ORD-done");

        verify(order, never()).longRunningOrderProcess();
        verify(eventPublisher, never()).publishOrderProcessed(any());
    }

    @Test
    void findOrderDelegatesToTheRepository() {
        Order order = new Order("ORD-1", 42.5, "a@b.com");
        when(orderRepository.findById("ORD-1")).thenReturn(Optional.of(order));

        assertThat(orderService.findOrder("ORD-1")).contains(order);
        assertThat(orderService.findOrder("missing")).isEmpty();
    }
}
