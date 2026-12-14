package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.FlightLimits;
import com.amigoscode.interview.flight.FlightPlan;
import com.amigoscode.interview.flight.FlightRule;
import com.amigoscode.interview.flight.Violation;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/**
 * Long-distance flights: flights longer than 9,000 km must take off between 06:00 and 14:00.
 *
 * <p>Decisions: "longer than 9,000 km" is strict — a flight of exactly 9,000 km is not
 * long-distance. "Between 06:00 and 14:00" is read inclusively — both 06:00 and 14:00 are
 * allowed. The take-off time is a plain local time (the brief gives no date or timezone; it is
 * read as local time at departure).
 */
@Component
@Order(2)
public class LongDistanceWindowRule implements FlightRule {

    private final FlightLimits limits;

    public LongDistanceWindowRule(FlightLimits limits) {
        this.limits = limits;
    }

    /** For plain unit tests, with the brief's default limits. */
    public LongDistanceWindowRule() {
        this(FlightLimits.defaults());
    }

    @Override
    public List<Violation> evaluate(FlightPlan plan, double distanceKm) {
        if (distanceKm <= limits.longDistanceThresholdKm()) {
            return List.of();
        }
        LocalTime takeOff = plan.takeOffTime();
        if (!takeOff.isBefore(limits.longDistanceWindowStart())
                && !takeOff.isAfter(limits.longDistanceWindowEnd())) {
            return List.of();
        }
        return List.of(new Violation(Violation.LONG_DISTANCE_WINDOW, String.format(Locale.ROOT,
                "Flight distance %.0f km exceeds %.0f km, so take-off must be between %s and %s, but was %s",
                distanceKm, limits.longDistanceThresholdKm(),
                limits.longDistanceWindowStart(), limits.longDistanceWindowEnd(), takeOff)));
    }
}
