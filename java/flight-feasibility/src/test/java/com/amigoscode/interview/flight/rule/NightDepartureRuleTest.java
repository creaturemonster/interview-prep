package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.Coordinates;
import com.amigoscode.interview.flight.FlightPlan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class NightDepartureRuleTest {

    private final NightDepartureRule rule = new NightDepartureRule();

    private static FlightPlan plan(String time) {
        return new FlightPlan("IB2570", LocalTime.parse(time), 100,
                new Coordinates(0, 0), new Coordinates(0, 1));
    }

    /** 02:00 is the case the always-false AND form would miss. */
    @ParameterizedTest
    @ValueSource(strings = {"23:00", "23:59", "00:00", "02:00", "04:59"})
    void nightDeparturesAreRejected(String time) {
        assertThat(rule.evaluate(plan(time), 100)).hasSize(1)
                .first().extracting("code").isEqualTo("NIGHT_DEPARTURE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"05:00", "10:00", "22:59"})
    void dayAndEveningDeparturesPass(String time) {
        assertThat(rule.evaluate(plan(time), 100)).isEmpty();
    }

    @Test
    void distanceDoesNotMatterForTheCurfew() {
        assertThat(rule.evaluate(plan("02:00"), 15_000)).hasSize(1);
    }
}
