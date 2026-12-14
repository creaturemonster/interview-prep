package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.Coordinates;
import com.amigoscode.interview.flight.FlightPlan;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class MaximumRangeRuleTest {

    private final MaximumRangeRule rule = new MaximumRangeRule();

    private static FlightPlan plan(int passengers) {
        return new FlightPlan("IB2570", LocalTime.of(10, 0), passengers,
                new Coordinates(0, 0), new Coordinates(0, 1));
    }

    @Test
    void exactly150PassengersUsesThe12000KmBand() {
        assertThat(rule.evaluate(plan(150), 11_000)).isEmpty();
        assertThat(rule.evaluate(plan(150), 8_500)).isEmpty();
    }

    @Test
    void over150PassengersUsesThe8000KmBand() {
        assertThat(rule.evaluate(plan(151), 8_500)).hasSize(1);
        assertThat(rule.evaluate(plan(300), 8_500)).hasSize(1);
    }

    @Test
    void distanceExactlyAtTheLimitIsAllowed() {
        assertThat(rule.evaluate(plan(150), 12_000.0)).isEmpty();
        assertThat(rule.evaluate(plan(151), 8_000.0)).isEmpty();
    }

    @Test
    void distanceJustOverTheLimitIsRejectedWithTheRangeCode() {
        assertThat(rule.evaluate(plan(150), 12_000.01)).hasSize(1)
                .first().extracting("code").isEqualTo("MAX_RANGE_EXCEEDED");
        assertThat(rule.evaluate(plan(151), 8_000.01)).hasSize(1);
    }

    @Test
    void shortFlightsPassInBothBands() {
        assertThat(rule.evaluate(plan(1), 500)).isEmpty();
        assertThat(rule.evaluate(plan(400), 500)).isEmpty();
    }
}
