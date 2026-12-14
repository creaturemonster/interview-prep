package com.foodtakeway.event;

public record OrderPlacedEvent(String orderId, String userEmail, double amount) {
}
