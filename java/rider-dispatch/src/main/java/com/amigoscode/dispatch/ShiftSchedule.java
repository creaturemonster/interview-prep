package com.amigoscode.dispatch;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Story 2: each rider's shifts for the day, stored merged and sorted so lookups
 * never re-merge. Synchronized so concurrent dispatch reads see a consistent schedule.
 */
public final class ShiftSchedule {

    private final Map<String, List<Shift>> byRider = new HashMap<>();

    public synchronized void addShift(String riderId, LocalTime start, LocalTime end) {
        requireRiderId(riderId);
        List<Shift> all = new ArrayList<>(byRider.getOrDefault(riderId, List.of()));
        all.add(new Shift(start, end));
        byRider.put(riderId, merge(all));
    }

    /** The rider's shifts, merged and sorted by start. Empty for an unknown rider. */
    public synchronized List<Shift> shiftsOf(String riderId) {
        requireRiderId(riderId);
        return byRider.getOrDefault(riderId, List.of());
    }

    public synchronized boolean isOnShift(String riderId, LocalTime time) {
        Objects.requireNonNull(time, "time");
        for (Shift shift : shiftsOf(riderId)) {
            if (time.isBefore(shift.start())) {
                return false; // sorted, disjoint: later shifts start even later
            }
            if (shift.contains(time)) {
                return true;
            }
        }
        return false;
    }

    /** Merge overlapping and touching shifts: sort by start, then fold. O(n log n). */
    public static List<Shift> merge(List<Shift> shifts) {
        Objects.requireNonNull(shifts, "shifts");
        List<Shift> sorted = new ArrayList<>(shifts);
        sorted.sort(Comparator.comparing(Shift::start).thenComparing(Shift::end));
        List<Shift> merged = new ArrayList<>();
        for (Shift next : sorted) {
            if (merged.isEmpty()) {
                merged.add(next);
                continue;
            }
            Shift last = merged.get(merged.size() - 1);
            if (!next.start().isAfter(last.end())) {
                LocalTime end = next.end().isAfter(last.end()) ? next.end() : last.end();
                merged.set(merged.size() - 1, new Shift(last.start(), end));
            } else {
                merged.add(next);
            }
        }
        return List.copyOf(merged);
    }

    private static void requireRiderId(String riderId) {
        if (riderId == null || riderId.isBlank()) {
            throw new IllegalArgumentException("rider id must not be blank");
        }
    }
}
