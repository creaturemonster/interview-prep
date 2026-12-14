package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.FlightLimits;
import com.amigoscode.interview.flight.FlightPlan;
import com.amigoscode.interview.flight.FlightRule;
import com.amigoscode.interview.flight.Violation;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Maximum flight range: flights with 150 passengers or fewer cannot exceed 12,000 km;
 * flights with more than 150 passengers cannot exceed 8,000 km.
 *
 * <p>Decisions: exactly 150 passengers falls in the 12,000 km band ("150 or fewer"), and a
 * distance exactly equal to the limit is allowed ("cannot exceed" — only {@code >} violates).
 */
@Component
@Order(1)
public class MaximumRangeRule implements FlightRule {

    private final FlightLimits limits;

    public MaximumRangeRule(FlightLimits limits) {
        this.limits = limits;
    }

    /** For plain unit tests, with the brief's default limits. */
    public MaximumRangeRule() {
        this(FlightLimits.defaults());
    }

    @Override
    public List<Violation> evaluate(FlightPlan plan, double distanceKm) {
        double maxKm = plan.passengers() <= limits.passengerBandThreshold()
                ? limits.maxRangeLowBandKm()
                : limits.maxRangeHighBandKm();
        if (distanceKm <= maxKm) {
            return List.of();
        }
        return List.of(new Violation(Violation.MAX_RANGE_EXCEEDED, String.format(Locale.ROOT,
                "Flight distance %.0f km exceeds the maximum range of %.0f km for %d passengers",
                distanceKm, maxKm, plan.passengers())));
    }
}
