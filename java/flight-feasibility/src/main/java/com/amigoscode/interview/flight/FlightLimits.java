package com.amigoscode.interview.flight;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.LocalTime;

/**
 * Every threshold from the brief, bound type-safely from {@code flight.limits} in
 * {@code application.yml} (Task 11). The defaults are the brief's own values, so the app
 * behaves identically with no configuration at all; invalid configuration fails at startup
 * via {@code @Validated}, not on the first request.
 *
 * <p>Rules can also be built with {@link #defaults()} (or a hand-made instance) in plain unit
 * tests — no Spring context needed.
 */
@Validated
@ConfigurationProperties(prefix = "flight.limits")
public record FlightLimits(
        @Positive int passengerBandThreshold,
        @Positive double maxRangeLowBandKm,
        @Positive double maxRangeHighBandKm,
        @Positive double longDistanceThresholdKm,
        @NotNull LocalTime longDistanceWindowStart,
        @NotNull LocalTime longDistanceWindowEnd,
        @NotNull LocalTime westboundLatestTakeOff,
        @Positive double westboundMaxDistanceKm,
        @NotNull LocalTime nightWindowStart,
        @NotNull LocalTime nightWindowEnd) {

    public static FlightLimits defaults() {
        return new FlightLimits(
                150,
                12_000.0,
                8_000.0,
                9_000.0,
                LocalTime.of(6, 0),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                3_000.0,
                LocalTime.of(23, 0),
                LocalTime.of(5, 0));
    }
}
