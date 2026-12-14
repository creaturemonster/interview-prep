package com.amigoscode.interview.flight;

import com.amigoscode.interview.flight.rule.LongDistanceWindowRule;
import com.amigoscode.interview.flight.rule.MaximumRangeRule;
import com.amigoscode.interview.flight.rule.NightDepartureRule;
import com.amigoscode.interview.flight.rule.WestboundRule;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FlightFeasibilityServiceTest {

    private final FlightFeasibilityService service = new FlightFeasibilityService(
            new HaversineDistanceCalculator(),
            List.of(new MaximumRangeRule(), new LongDistanceWindowRule(),
                    new WestboundRule(), new NightDepartureRule()));

    /** 9,062 km west along the equator (81.5 degrees), 200 passengers, 16:00 — breaks everything except the curfew. */
    @Test
    void aFlightBreakingEveryBriefRuleGetsFourMessagesInRuleOrder() {
        FlightPlan plan = new FlightPlan("IB2570", LocalTime.of(16, 0), 200,
                new Coordinates(0, 91.5), new Coordinates(0, 10));
        FeasibilityResponse response = service.assess(plan);
        assertThat(response.feasible()).isFalse();
        assertThat(response.feedback()).hasSize(4);
        assertThat(service.violations(plan)).extracting(Violation::code).containsExactly(
                "MAX_RANGE_EXCEEDED", "LONG_DISTANCE_WINDOW",
                "WESTBOUND_TAKE_OFF_TOO_LATE", "WESTBOUND_DISTANCE_EXCEEDED");
    }

    @Test
    void theReadmeExampleIsFeasible() {
        FlightPlan plan = FlightPlan.from(new FlightPlanRequest(
                "IB2570", LocalTime.of(10, 30), 180, 41.3851, 2.1734, 51.5074, -0.1278));
        FeasibilityResponse response = service.assess(plan);
        assertThat(response.feasible()).isTrue();
        assertThat(response.feedback()).isEmpty();
    }

    @Test
    void aNightDepartureAddsExactlyOneMoreMessage() {
        FlightPlan plan = new FlightPlan("IB2570", LocalTime.of(2, 0), 100,
                new Coordinates(0, 10), new Coordinates(0, 11));
        assertThat(service.assess(plan).feedback()).hasSize(1);
    }
}
