package com.amigoscode.interview.flight;

/**
 * Whether a flight travels west, decided by the shortest way round the globe (Task 12).
 *
 * <p>The naive test ({@code arrivalLongitude < departureLongitude}) is wrong across the
 * antimeridian: Tokyo (139.65) to Los Angeles (-118.24) has a smaller arrival longitude, yet
 * the great-circle route heads east across the Pacific. Normalising the longitude difference
 * into (-180, 180] first gives the direction of the shorter arc, which is the route flown.
 *
 * <p>A difference of exactly 0 (same meridian, due north/south) or exactly 180 (antipodal
 * longitudes, where east and west are equally long) is not westbound.
 */
public final class Direction {

    private Direction() {
    }

    public static boolean isWestbound(Coordinates from, Coordinates to) {
        return normalisedLongitudeDifference(from.longitude(), to.longitude()) < 0;
    }

    /** The signed shortest longitude change from {@code fromLongitude} to {@code toLongitude}, in (-180, 180]. */
    static double normalisedLongitudeDifference(double fromLongitude, double toLongitude) {
        double diff = (toLongitude - fromLongitude) % 360.0;
        if (diff <= -180.0) {
            diff += 360.0;
        } else if (diff > 180.0) {
            diff -= 360.0;
        }
        return diff;
    }
}
