package com.amigoscode.interview.flight.rule;

import com.amigoscode.interview.flight.Direction;
import com.amigoscode.interview.flight.FlightLimits;
import com.amigoscode.interview.flight.FlightPlan;
import com.amigoscode.interview.flight.FlightRule;
import com.amigoscode.interview.flight.Violation;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Westbound flights must take off before 15:00 and must not exceed 3,000 km.
 *
 * <p>Two separate conditions, so two separate violations: a flight that is both too late and
 * too far reports both, in a fixed order (time first, then distance).
 *
 * <p>Decisions: "travelling west" is decided by the shortest way round (see {@link Direction});
 * "before 15:00" is strict — 15:00 itself is too late; "not exceed 3,000 km" allows exactly
 * 3,000 km.
 */
@Component
@Order(3)
public class WestboundRule implements FlightRule {

    private final FlightLimits limits;

    public WestboundRule(FlightLimits limits) {
        this.limits = limits;
    }

    /** For plain unit tests, with the brief's default limits. */
    public WestboundRule() {
        this(FlightLimits.defaults());
    }

    @Override
    public List<Violation> evaluate(FlightPlan plan, double distanceKm) {
        if (!Direction.isWestbound(plan.departure(), plan.arrival())) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>(2);
        if (!plan.takeOffTime().isBefore(limits.westboundLatestTakeOff())) {
            violations.add(new Violation(Violation.WESTBOUND_TAKE_OFF_TOO_LATE, String.format(Locale.ROOT,
                    "Westbound flights must take off before %s, but take-off was %s",
                    limits.westboundLatestTakeOff(), plan.takeOffTime())));
        }
        if (distanceKm > limits.westboundMaxDistanceKm()) {
            violations.add(new Violation(Violation.WESTBOUND_DISTANCE_EXCEEDED, String.format(Locale.ROOT,
                    "Westbound flight distance %.0f km exceeds the maximum of %.0f km for westbound flights",
                    distanceKm, limits.westboundMaxDistanceKm())));
        }
        return List.copyOf(violations);
    }
}
