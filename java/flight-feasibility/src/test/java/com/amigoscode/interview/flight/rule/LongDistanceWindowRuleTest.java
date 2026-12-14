package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.Coordinates;
import com.amigoscode.interview.flight.FlightPlan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class LongDistanceWindowRuleTest {

    private final LongDistanceWindowRule rule = new LongDistanceWindowRule();

    private static FlightPlan plan(String time) {
        return new FlightPlan("IB2570", LocalTime.parse(time), 100,
                new Coordinates(0, 0), new Coordinates(0, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"06:00", "06:01", "10:00", "13:59", "14:00"})
    void longFlightsInsideTheInclusiveWindowPass(String time) {
        assertThat(rule.evaluate(plan(time), 9_500)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"05:59", "14:01", "20:00", "00:30"})
    void longFlightsOutsideTheWindowFail(String time) {
        assertThat(rule.evaluate(plan(time), 9_500)).hasSize(1)
                .first().extracting("code").isEqualTo("LONG_DISTANCE_WINDOW");
    }

    @Test
    void exactly9000KmIsNotLongDistance() {
        assertThat(rule.evaluate(plan("20:00"), 9_000.0)).isEmpty();
    }

    @Test
    void justOver9000KmIsLongDistance() {
        assertThat(rule.evaluate(plan("20:00"), 9_000.01)).hasSize(1);
    }

    @Test
    void shortFlightsMayTakeOffAnyTime() {
        assertThat(rule.evaluate(plan("03:00"), 8_000)).isEmpty();
    }
}
