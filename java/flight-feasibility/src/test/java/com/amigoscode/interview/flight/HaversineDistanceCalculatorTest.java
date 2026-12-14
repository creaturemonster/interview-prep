package com.amigoscode.interview.flight;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.Assertions.withinPercentage;

class HaversineDistanceCalculatorTest {

    private final HaversineDistanceCalculator calculator = new HaversineDistanceCalculator();

    @Test
    void barcelonaToLondonIsAbout1139Km() {
        assertThat(calculator.distanceKm(new Coordinates(41.3851, 2.1734), new Coordinates(51.5074, -0.1278)))
                .isCloseTo(1_139.1, withinPercentage(0.1));
    }

    @Test
    void barcelonaToSydneyIsAbout17180Km() {
        assertThat(calculator.distanceKm(new Coordinates(41.3851, 2.1734), new Coordinates(-33.8688, 151.2093)))
                .isCloseTo(17_180.2, withinPercentage(0.1));
    }

    @Test
    void samePointIsZero() {
        assertThat(calculator.distanceKm(new Coordinates(10, 20), new Coordinates(10, 20)))
                .isCloseTo(0.0, within(1e-9));
    }

    @Test
    void distanceIsSymmetric() {
        Coordinates a = new Coordinates(41.3851, 2.1734);
        Coordinates b = new Coordinates(-33.8688, 151.2093);
        assertThat(calculator.distanceKm(a, b)).isCloseTo(calculator.distanceKm(b, a), within(1e-6));
    }

    @Test
    void antipodalPointsAreHalfTheCircumferenceAndNotNaN() {
        double half = Math.PI * HaversineDistanceCalculator.EARTH_RADIUS_KM;
        assertThat(calculator.distanceKm(new Coordinates(10, 20), new Coordinates(-10, -160)))
                .isCloseTo(half, withinPercentage(0.1));
        assertThat(calculator.distanceKm(new Coordinates(90, 0), new Coordinates(-90, 0)))
                .isCloseTo(half, withinPercentage(0.1));
    }

    @Test
    void crossingTheAntimeridianTakesTheShortWayRound() {
        assertThat(calculator.distanceKm(new Coordinates(0, 179.5), new Coordinates(0, -179.5)))
                .isCloseTo(HaversineDistanceCalculator.EARTH_RADIUS_KM * Math.toRadians(1), withinPercentage(0.1));
    }
}
