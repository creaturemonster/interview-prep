package com.foodtakeway.dto;

import com.foodtakeway.domain.Order;

public record OrderResponse(String orderId, double amount, String status) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getOrderId(),
                order.getAmount(),
                order.isProcessed() ? "PROCESSED" : "PLACED");
    }
}
