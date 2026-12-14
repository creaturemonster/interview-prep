package com.foodtakeway;

import com.foodtakeway.service.DiscountService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DiscountServiceTest {

    private final DiscountService discountService = new DiscountService(100, 10);

    @Test
    void amountAboveThresholdGetsTenPercentOff() {
        assertThat(discountService.applyDiscount(150)).isCloseTo(135.0, within(0.001));
    }

    @Test
    void amountJustAboveThresholdGetsTenPercentOff() {
        assertThat(discountService.applyDiscount(100.5)).isCloseTo(90.45, within(0.001));
    }

    @Test
    void amountExactlyAtThresholdPaysFullPrice() {
        assertThat(discountService.applyDiscount(100)).isCloseTo(100.0, within(0.001));
    }

    @Test
    void amountBelowThresholdPaysFullPrice() {
        assertThat(discountService.applyDiscount(40)).isCloseTo(40.0, within(0.001));
    }
}
