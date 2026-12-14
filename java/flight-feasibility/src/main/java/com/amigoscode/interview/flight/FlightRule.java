package com.amigoscode.interview.flight;

import java.util.List;

/**
 * One feasibility rule (Task 7). Each rule is its own {@code @Component}; Spring injects every
 * implementation into {@link FlightFeasibilityService} in {@code @Order} sequence, so adding a
 * rule means adding one class — no edits to the service or to any other rule.
 *
 * <p>Rules receive the distance pre-computed (once per request, by the service) and return one
 * {@link Violation} per broken condition — a rule with two conditions may return two.
 */
public interface FlightRule {

    List<Violation> evaluate(FlightPlan plan, double distanceKm);
}
