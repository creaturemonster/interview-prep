package com.amigoscode.interview.flight;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalTime;

/**
 * The incoming flight plan, as described in the assessment brief.
 *
 * <p>The types are boxed on purpose: a field missing from the JSON arrives as {@code null} rather
 * than silently becoming {@code 0}. Validation (Task 8) therefore treats every field as required:
 * {@code @NotNull} everywhere, a non-blank flight number, at least one passenger, latitude within
 * ±90 and longitude within ±180 — with the limits themselves allowed.
 */
public record FlightPlanRequest(
        @NotBlank String flightNumber,
        @NotNull LocalTime takeOffTime,
        @NotNull @Positive Integer passengers,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double departureLatitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double departureLongitude,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double arrivalLatitude,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double arrivalLongitude) {
}
