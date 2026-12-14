package com.amigoscode.fixit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void ofEurosConvertsToCentsHalfUp() {
        assertThat(Money.ofEuros(2.49)).isEqualTo(Money.ofCents(249));
        assertThat(Money.ofEuros(2.9665)).isEqualTo(Money.ofCents(297));
    }

    @Test
    void percentOffRoundsHalfUpToTheCent() {
        // 349 * 0.85 = 296.65 cents -> 297
        assertThat(Money.ofCents(349).percentOff(15)).isEqualTo(Money.ofCents(297));
        assertThat(Money.ofCents(100).percentOff(15)).isEqualTo(Money.ofCents(85));
    }

    @Test
    void minusFloorAtZeroNeverGoesNegative() {
        assertThat(Money.ofCents(50).minusFloorAtZero(Money.ofCents(100))).isEqualTo(Money.ZERO);
        assertThat(Money.ofCents(349).minusFloorAtZero(Money.ofCents(100))).isEqualTo(Money.ofCents(249));
    }

    @Test
    void plusAndTimesAreExact() {
        assertThat(Money.ofCents(249).plus(Money.ofCents(50).times(2))).isEqualTo(Money.ofCents(349));
    }

    @Test
    void percentOffRejectsOutOfRangePercents() {
        assertThatThrownBy(() -> Money.ofCents(100).percentOff(101))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
