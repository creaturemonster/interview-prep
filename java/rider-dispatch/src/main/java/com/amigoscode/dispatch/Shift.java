package com.amigoscode.dispatch;

import java.time.LocalTime;
import java.util.Objects;

/**
 * A shift within one day, half-open [start, end): on shift at start, off at end.
 * An overnight shift is two shifts (22:00-LocalTime.MAX and 00:00-02:00) because
 * LocalTime has no 24:00.
 */
public record Shift(LocalTime start, LocalTime end) {

    public Shift {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("shift must start before it ends: " + start + ".." + end);
        }
    }

    public boolean contains(LocalTime time) {
        Objects.requireNonNull(time, "time");
        return !time.isBefore(start) && time.isBefore(end);
    }
}
