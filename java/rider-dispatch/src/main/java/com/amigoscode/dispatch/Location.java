package com.amigoscode.dispatch;

/**
 * A point on Earth in decimal degrees.
 *
 * <p>Distance choice: haversine on a sphere of radius 6,371 km. Trade-off: a few
 * trig calls per comparison, in return for accuracy at any range and correct
 * behaviour across the antimeridian (the sin^2(dLon/2) term is periodic, so a
 * 359.8-degree raw longitude gap collapses to the short 0.2-degree hop) and at
 * the poles. The equirectangular approximation is cheaper but only trustworthy
 * inside a small area.
 */
public record Location(double lat, double lon) {

    static final double EARTH_RADIUS_KM = 6_371.0;

    public Location {
        // Negated in-range checks so NaN (which fails every comparison) is rejected too.
        if (!(lat >= -90.0 && lat <= 90.0)) {
            throw new IllegalArgumentException("latitude out of [-90, 90]: " + lat);
        }
        if (!(lon >= -180.0 && lon <= 180.0)) {
            throw new IllegalArgumentException("longitude out of [-180, 180]: " + lon);
        }
    }

    /** Great-circle distance to {@code other} in kilometres (haversine). */
    public double distanceKmTo(Location other) {
        double lat1 = Math.toRadians(lat);
        double lat2 = Math.toRadians(other.lat);
        double halfDLat = Math.toRadians(other.lat - lat) / 2;
        double halfDLon = Math.toRadians(other.lon - lon) / 2;
        double sinLat = Math.sin(halfDLat);
        double sinLon = Math.sin(halfDLon);
        double a = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1.0, a)));
    }
}
