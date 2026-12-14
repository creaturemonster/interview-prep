package com.amigoscode.interview.flight;

import java.time.LocalTime;

/**
 * A validated flight plan in domain terms. Built only from a request that has already passed
 * validation, so every component is present and in range and rules never null-check.
 */
public record FlightPlan(
        String flightNumber,
        LocalTime takeOffTime,
        int passengers,
        Coordinates departure,
        Coordinates arrival) {

    public static FlightPlan from(FlightPlanRequest request) {
        return new FlightPlan(
                request.flightNumber(),
                request.takeOffTime(),
                request.passengers(),
                new Coordinates(request.departureLatitude(), request.departureLongitude()),
                new Coordinates(request.arrivalLatitude(), request.arrivalLongitude()));
    }
}
