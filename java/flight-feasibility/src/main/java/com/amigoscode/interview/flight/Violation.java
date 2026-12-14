package com.amigoscode.interview.flight;

/**
 * One broken condition: a stable machine-readable {@code code} (Task 13 seam — it does not
 * change when the wording does, and is the key a translation would hang off) plus the
 * human-readable {@code message} shown to the operator today.
 *
 * <p>The HTTP contract keeps {@code feedback} as a list of message strings, so the service
 * projects violations to their messages; surfacing the codes later is an additive change.
 */
public record Violation(String code, String message) {

    public static final String MAX_RANGE_EXCEEDED = "MAX_RANGE_EXCEEDED";
    public static final String LONG_DISTANCE_WINDOW = "LONG_DISTANCE_WINDOW";
    public static final String WESTBOUND_TAKE_OFF_TOO_LATE = "WESTBOUND_TAKE_OFF_TOO_LATE";
    public static final String WESTBOUND_DISTANCE_EXCEEDED = "WESTBOUND_DISTANCE_EXCEEDED";
    public static final String NIGHT_DEPARTURE = "NIGHT_DEPARTURE";
}
