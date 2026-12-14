package com.amigoscode.dispatch;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShiftScheduleTest {

    static LocalTime t(String s) { return LocalTime.parse(s); }
    static Shift shift(String a, String b) { return new Shift(t(a), t(b)); }

    @Test
    void mergesOverlappingTouchingContainedAndUnsortedKeepingGaps() {
        assertThat(ShiftSchedule.merge(List.of(shift("10:00", "13:00"), shift("12:00", "15:00"))))
                .containsExactly(shift("10:00", "15:00"));
        assertThat(ShiftSchedule.merge(List.of(shift("10:00", "12:00"), shift("12:00", "14:00"))))
                .containsExactly(shift("10:00", "14:00"));
        assertThat(ShiftSchedule.merge(List.of(shift("09:00", "17:00"), shift("11:00", "12:00"))))
                .containsExactly(shift("09:00", "17:00"));
        assertThat(ShiftSchedule.merge(List.of(
                shift("18:00", "22:00"), shift("08:00", "10:00"), shift("11:00", "14:00"))))
                .containsExactly(shift("08:00", "10:00"), shift("11:00", "14:00"), shift("18:00", "22:00"));
        assertThat(ShiftSchedule.merge(List.of())).isEmpty();
    }

    @Test
    void shiftValidation() {
        assertThatThrownBy(() -> shift("12:00", "12:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> shift("14:00", "12:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Shift(null, t("12:00"))).isInstanceOf(NullPointerException.class);
    }

    @Test
    void isOnShiftHalfOpenUnknownAndStoredMerged() {
        ShiftSchedule s = new ShiftSchedule();
        s.addShift("r1", t("12:00"), t("14:00"));
        s.addShift("r1", t("10:00"), t("12:00"));
        assertThat(s.shiftsOf("r1")).containsExactly(shift("10:00", "14:00"));
        assertThat(s.isOnShift("r1", t("09:59"))).isFalse();
        assertThat(s.isOnShift("r1", t("10:00"))).isTrue();
        assertThat(s.isOnShift("r1", t("14:00"))).isFalse();
        assertThat(s.shiftsOf("ghost")).isEmpty();
        assertThat(s.isOnShift("ghost", t("12:00"))).isFalse();
        assertThatThrownBy(() -> s.addShift(" ", t("10:00"), t("11:00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
