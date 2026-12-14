package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.Coordinates;
import com.amigoscode.interview.flight.FlightPlan;
import com.amigoscode.interview.flight.Violation;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WestboundRuleTest {

    private final WestboundRule rule = new WestboundRule();

    private static FlightPlan westbound(String time) {
        return new FlightPlan("IB2570", LocalTime.parse(time), 100,
                new Coordinates(0, 40), new Coordinates(0, 10));
    }

    private static FlightPlan eastbound(String time) {
        return new FlightPlan("IB2570", LocalTime.parse(time), 100,
                new Coordinates(0, 10), new Coordinates(0, 40));
    }

    @Test
    void shortWestboundBefore1500Passes() {
        assertThat(rule.evaluate(westbound("14:59"), 2_900)).isEmpty();
    }

    @Test
    void westboundAtExactly1500IsTooLate() {
        assertThat(rule.evaluate(westbound("15:00"), 2_900)).hasSize(1)
                .first().extracting("code").isEqualTo("WESTBOUND_TAKE_OFF_TOO_LATE");
    }

    @Test
    void westboundAtExactly3000KmIsAllowed() {
        assertThat(rule.evaluate(westbound("10:00"), 3_000.0)).isEmpty();
    }

    @Test
    void westboundOver3000KmFailsOnDistanceOnly() {
        assertThat(rule.evaluate(westbound("10:00"), 3_000.01)).hasSize(1)
                .first().extracting("code").isEqualTo("WESTBOUND_DISTANCE_EXCEEDED");
    }

    @Test
    void westboundBreakingBothConditionsReportsBothInFixedOrder() {
        List<Violation> violations = rule.evaluate(westbound("16:00"), 5_000);
        assertThat(violations).extracting(Violation::code)
                .containsExactly("WESTBOUND_TAKE_OFF_TOO_LATE", "WESTBOUND_DISTANCE_EXCEEDED");
    }

    @Test
    void eastboundFlightsAreUnaffected() {
        assertThat(rule.evaluate(eastbound("20:00"), 7_000)).isEmpty();
    }

    @Test
    void tokyoToLosAngelesIsUnaffected() {
        FlightPlan plan = new FlightPlan("JL1", LocalTime.of(16, 0), 100,
                new Coordinates(35.6762, 139.6503), new Coordinates(34.0522, -118.2437));
        assertThat(rule.evaluate(plan, 8_819)).isEmpty();
    }
}
