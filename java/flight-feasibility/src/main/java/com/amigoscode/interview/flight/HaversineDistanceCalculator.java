package com.amigoscode.interview.flight;

import org.springframework.stereotype.Component;

/**
 * Great-circle distance via the Haversine formula, implemented by hand (no geo library),
 * using the Earth's mean radius of 6,371 km as the brief's checks require.
 */
@Component
public class HaversineDistanceCalculator {

    public static final double EARTH_RADIUS_KM = 6_371.0;

    public double distanceKm(Coordinates from, Coordinates to) {
        double lat1 = Math.toRadians(from.latitude());
        double lat2 = Math.toRadians(to.latitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(to.longitude() - from.longitude());

        double sinHalfLat = Math.sin(dLat / 2);
        double sinHalfLon = Math.sin(dLon / 2);
        double a = sinHalfLat * sinHalfLat
                + Math.cos(lat1) * Math.cos(lat2) * sinHalfLon * sinHalfLon;
        // Rounding can push a hair above 1 for (near-)antipodal points; asin of that is NaN.
        double clamped = Math.clamp(a, 0.0, 1.0);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(clamped));
    }
}
