package com.foodtakeway.event;

public record OrderProcessedEvent(String orderId, String userEmail, double amount, String status) {
}
