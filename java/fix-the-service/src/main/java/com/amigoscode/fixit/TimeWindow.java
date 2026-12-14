package com.amigoscode.fixit;

import java.time.LocalTime;
import java.util.Objects;

/**
 * A half-open time window: {@code start} included, {@code end} excluded, written once
 * here instead of as hand-written hour comparisons at every call site (the original
 * lunch window used {@code <=} on its end hour while the dinner window used {@code <}).
 */
public record TimeWindow(LocalTime start, LocalTime end) {

    public TimeWindow {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("window start must be before end: " + start + ".." + end);
        }
    }

    public static TimeWindow of(int startHour, int endHour) {
        return new TimeWindow(LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    public boolean contains(LocalTime time) {
        return !time.isBefore(start) && time.isBefore(end);
    }
}
