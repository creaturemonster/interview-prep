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
 * Task 10 addition, implemented exactly as Task 7 promises: one new class, no edits to any
 * existing rule or to the service. Rule: no take-offs between 23:00 and 05:00.
 *
 * <p>The window spans midnight, so the test must be an OR — {@code time >= 23:00 || time < 05:00}.
 * The natural AND form is always false and would silently disable the rule; the unit tests pin
 * 02:00, 23:00 and 04:59 as violations and 05:00 / 22:59 as allowed.
 */
@Component
@Order(4)
public class NightDepartureRule implements FlightRule {

    private final FlightLimits limits;

    public NightDepartureRule(FlightLimits limits) {
        this.limits = limits;
    }

    /** For plain unit tests, with the brief's default limits. */
    public NightDepartureRule() {
        this(FlightLimits.defaults());
    }

    @Override
    public List<Violation> evaluate(FlightPlan plan, double distanceKm) {
        LocalTime takeOff = plan.takeOffTime();
        boolean inNightWindow = !takeOff.isBefore(limits.nightWindowStart())
                || takeOff.isBefore(limits.nightWindowEnd());
        if (!inNightWindow) {
            return List.of();
        }
        return List.of(new Violation(Violation.NIGHT_DEPARTURE, String.format(Locale.ROOT,
                "Take-off at %s is not allowed: no take-offs between %s and %s",
                takeOff, limits.nightWindowStart(), limits.nightWindowEnd())));
    }
}
