package com.foodtakeway.service;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Applies the order discount rule. Threshold and percentage are configurable
 * via {@code order.discount.threshold} and {@code order.discount.percentage}.
 */
@Service
@Getter
public class DiscountService {

    private final double threshold;
    private final double percentage;

    public DiscountService(
            @Value("${order.discount.threshold:100}") double threshold,
            @Value("${order.discount.percentage:10}") double percentage) {
        this.threshold = threshold;
        this.percentage = percentage;
    }

    /** Returns the amount after the discount: strictly above the threshold earns the discount. */
    public double applyDiscount(double amount) {
        if (amount > threshold) {
            return amount * (1 - percentage / 100.0);
        }
        return amount;
    }
}
