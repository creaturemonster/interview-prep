package com.amigoscode.interview.flight;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Runs one assessment: computes the distance once, then asks every {@link FlightRule} Spring
 * discovered (in {@code @Order} sequence, so feedback order is deterministic). This class names
 * no concrete rule — that is what makes adding a rule a one-class change (Task 7).
 */
@Service
public class FlightFeasibilityService {

    private final HaversineDistanceCalculator distanceCalculator;
    private final List<FlightRule> rules;

    public FlightFeasibilityService(HaversineDistanceCalculator distanceCalculator, List<FlightRule> rules) {
        this.distanceCalculator = distanceCalculator;
        this.rules = List.copyOf(rules);
    }

    public FeasibilityResponse assess(FlightPlan plan) {
        double distanceKm = distanceCalculator.distanceKm(plan.departure(), plan.arrival());
        List<String> feedback = rules.stream()
                .flatMap(rule -> rule.evaluate(plan, distanceKm).stream())
                .map(Violation::message)
                .toList();
        return new FeasibilityResponse(feedback.isEmpty(), feedback);
    }

    /** The violations behind an assessment, codes included — for tests and future clients (Task 13). */
    public List<Violation> violations(FlightPlan plan) {
        double distanceKm = distanceCalculator.distanceKm(plan.departure(), plan.arrival());
        return rules.stream()
                .flatMap(rule -> rule.evaluate(plan, distanceKm).stream())
                .toList();
    }
}
