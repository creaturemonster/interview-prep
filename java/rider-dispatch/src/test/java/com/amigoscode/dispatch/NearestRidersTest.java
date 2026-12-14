package com.amigoscode.dispatch;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class NearestRidersTest {

    static final Location RESTAURANT = new Location(52.5200, 13.4050);

    static Rider rider(String id, double lat, double lon) {
        return new Rider(id, new Location(lat, lon));
    }

    static List<String> ids(List<Rider> riders) {
        return riders.stream().map(Rider::id).toList();
    }

    @Test
    void projectIsWiredUp() {
        assertThat(NearestRiders.class).isNotNull();
    }

    @Test
    void returnsTheKClosestClosestFirst() {
        List<Rider> riders = List.of(
                rider("far", 52.60, 13.40), rider("near", 52.521, 13.405),
                rider("mid", 52.53, 13.41), rider("farthest", 53.00, 13.40));
        assertThat(ids(NearestRiders.find(riders, RESTAURANT, 3, r -> true)))
                .containsExactly("near", "mid", "far");
    }

    @Test
    void distanceChecks() {
        assertThat(RESTAURANT.distanceKmTo(RESTAURANT)).isEqualTo(0.0);
        assertThat(RESTAURANT.distanceKmTo(new Location(48.1351, 11.5820))).isCloseTo(504, within(2.0));
        assertThat(new Location(0, 179.9).distanceKmTo(new Location(0, -179.9))).isCloseTo(22.24, within(0.05));
        assertThat(new Location(90, 180)).isNotNull();
        assertThat(new Location(-90, -180)).isNotNull();
    }

    @Test
    void rejectsBadCoordinatesAndRiders() {
        assertThatThrownBy(() -> new Location(90.1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Location(0, -180.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Location(Double.NaN, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Location(0, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rider(" ", RESTAURANT)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rider("a", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void tieBreakByIdInHeapAndSortRegardlessOfInputOrder() {
        List<Rider> riders = List.of(
                rider("c", 52.53, 13.405), rider("d", 52.53, 13.405),
                rider("b", 52.53, 13.405), rider("a", 52.53, 13.405));
        assertThat(ids(NearestRiders.find(riders, RESTAURANT, 3, r -> true))).containsExactly("a", "b", "c");
    }

    @Test
    void skipsUnavailableAndHandlesEdgeK() {
        List<Rider> riders = List.of(rider("near", 52.521, 13.405), rider("far", 52.60, 13.40));
        Set<String> busy = Set.of("near");
        assertThat(ids(NearestRiders.find(riders, RESTAURANT, 5, r -> !busy.contains(r.id()))))
                .containsExactly("far");
        assertThat(NearestRiders.find(riders, RESTAURANT, 0, r -> true)).isEmpty();
        assertThat(NearestRiders.find(List.of(), RESTAURANT, 5, r -> true)).isEmpty();
        assertThat(ids(NearestRiders.find(riders, RESTAURANT, Integer.MAX_VALUE, r -> true)))
                .containsExactly("near", "far");
        assertThatThrownBy(() -> NearestRiders.find(riders, RESTAURANT, -1, r -> true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NearestRiders.find(riders, null, 1, r -> true))
                .isInstanceOf(NullPointerException.class);
    }
}
