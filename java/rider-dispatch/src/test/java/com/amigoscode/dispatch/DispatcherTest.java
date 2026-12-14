package com.amigoscode.dispatch;

import com.amigoscode.dispatch.AssignmentResult.Assigned;
import com.amigoscode.dispatch.AssignmentResult.NoRiderAvailable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DispatcherTest {

    static final Location RESTAURANT = new Location(52.5200, 13.4050);
    static final Rider NEAR = new Rider("near", new Location(52.521, 13.405));
    static final Rider MID = new Rider("mid", new Location(52.530, 13.410));
    static final Rider FAR = new Rider("far", new Location(52.600, 13.400));

    MutableClock clock;
    ShiftSchedule schedule;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-09-30T12:00:00Z"));
        schedule = new ShiftSchedule();
    }

    void allDay(Rider... riders) {
        for (Rider r : riders) schedule.addShift(r.id(), LocalTime.MIN, LocalTime.MAX);
    }

    Dispatcher dispatcher(Rider... riders) { return new Dispatcher(List.of(riders), schedule, clock); }
    static Order order(String id) { return new Order(id, RESTAURANT); }

    @Test
    void onlyOnShiftRidersAreAvailableAndClockMovesAvailability() {
        schedule.addShift("near", LocalTime.of(12, 0), LocalTime.of(13, 0));
        allDay(MID);
        Dispatcher d = dispatcher(NEAR, MID, FAR);
        assertThat(d.nearestAvailable(RESTAURANT, 3)).containsExactly(NEAR, MID);
        clock.advance(Duration.ofHours(1));
        assertThat(d.nearestAvailable(RESTAURANT, 3)).containsExactly(MID);
    }

    @Test
    void assignCompleteLifecycle() {
        allDay(NEAR, MID);
        Dispatcher d = dispatcher(FAR, MID, NEAR);
        assertThat(d.assign(order("o1"))).isEqualTo(new Assigned(order("o1"), NEAR));
        assertThat(d.isBusy("near")).isTrue();
        assertThat(d.riderFor("o1")).contains(NEAR);
        assertThat(d.assign(order("o2"))).isEqualTo(new Assigned(order("o2"), MID));
        assertThat(d.assign(order("o3"))).isEqualTo(new NoRiderAvailable(order("o3")));
        assertThat(d.riderFor("o3")).isEmpty();
        // complete by value, not reference
        assertThat(d.complete(new String("o1"))).isTrue();
        assertThat(d.isBusy("near")).isFalse();
        assertThat(d.riderFor("o1")).isEmpty();
        assertThat(d.complete("o1")).isFalse();
        assertThat(d.complete("nope")).isFalse();
        // o3 can be assigned later, and a completed-then-reassigned rider is not freed by stale complete
        assertThat(d.assign(order("o3"))).isEqualTo(new Assigned(order("o3"), NEAR));
        assertThat(d.complete("o1")).isFalse();
        assertThat(d.isBusy("near")).isTrue();
    }

    @Test
    void duplicateAndBadInput() {
        allDay(NEAR, MID);
        Dispatcher d = dispatcher(NEAR, MID);
        d.assign(order("o1"));
        assertThatThrownBy(() -> d.assign(order("o1"))).isInstanceOf(IllegalStateException.class);
        assertThat(d.isBusy("mid")).isFalse();
        assertThatThrownBy(() -> dispatcher(NEAR, NEAR)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Dispatcher(List.of(), schedule, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> d.assign(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Order(" ", RESTAURANT)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> d.isBusy("ghost")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void offShiftRiderIsNotAssigned() {
        schedule.addShift("near", LocalTime.of(6, 0), LocalTime.of(11, 0));
        Dispatcher d = dispatcher(NEAR);
        assertThat(d.assign(order("o1"))).isInstanceOf(NoRiderAvailable.class);
        assertThat(d.isBusy("near")).isFalse();
    }
}
