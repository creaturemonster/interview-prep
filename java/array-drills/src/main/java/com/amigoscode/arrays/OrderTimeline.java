package com.amigoscode.arrays;

import java.util.Objects;
import java.util.OptionalLong;

/** Order placement times in epoch millis, sorted ascending. */
public final class OrderTimeline {

    private final long[] timestamps;

    public OrderTimeline(long[] sortedTimestamps) {
        Objects.requireNonNull(sortedTimestamps, "sortedTimestamps");
        for (int i = 1; i < sortedTimestamps.length; i++) {
            if (sortedTimestamps[i] < sortedTimestamps[i - 1]) {
                throw new IllegalArgumentException("timestamps not sorted ascending");
            }
        }
        this.timestamps = sortedTimestamps.clone();
    }

    private int lowerBound(long t) {
        int lo = 0, hi = timestamps.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (timestamps[mid] < t) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    public OptionalLong firstAtOrAfter(long t) {
        int idx = lowerBound(t);
        return idx < timestamps.length ? OptionalLong.of(timestamps[idx]) : OptionalLong.empty();
    }

    /** Orders with {@code from <= timestamp < to}. */
    public int countInWindow(long from, long to) {
        if (from > to) throw new IllegalArgumentException("from > to");
        return lowerBound(to) - lowerBound(from);
    }
}
