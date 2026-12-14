package com.amigoscode.lb;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoundRobinSelectionTest {

    @Test
    void cyclesAndWraps() {
        RoundRobinSelection rr = new RoundRobinSelection();
        List<String> addresses = List.of("a", "b", "c");
        assertThat(List.of(rr.select(addresses), rr.select(addresses), rr.select(addresses),
                rr.select(addresses))).containsExactly("a", "b", "c", "a");
    }

    @Test
    void emptyListThrowsNoInstances() {
        assertThatThrownBy(() -> new RoundRobinSelection().select(List.of()))
                .isInstanceOf(NoInstancesException.class);
        assertThatThrownBy(() -> new RandomSelection().select(List.of()))
                .isInstanceOf(NoInstancesException.class);
    }

    /** Counter seam: start at Integer.MAX_VALUE - 1 and cross the wrap to negative values. */
    @Test
    void keepsReturningValidAddressesAfterCounterPassesIntegerMaxValue() {
        RoundRobinSelection rr = new RoundRobinSelection(Integer.MAX_VALUE - 1);
        List<String> addresses = List.of("a", "b", "c");
        for (int i = 0; i < 10; i++) {
            assertThat(rr.select(addresses)).isIn(addresses);
        }
    }

    @Test
    void wrapSequenceIsExact() {
        // floorMod(MAX_VALUE-1,3), floorMod(MAX_VALUE,3), floorMod(MIN_VALUE,3), ...
        RoundRobinSelection rr = new RoundRobinSelection(Integer.MAX_VALUE - 1);
        List<String> addresses = List.of("a", "b", "c");
        assertThat(rr.select(addresses)).isEqualTo(addresses.get(Math.floorMod(Integer.MAX_VALUE - 1, 3)));
        assertThat(rr.select(addresses)).isEqualTo(addresses.get(Math.floorMod(Integer.MAX_VALUE, 3)));
        assertThat(rr.select(addresses)).isEqualTo(addresses.get(Math.floorMod(Integer.MIN_VALUE, 3)));
    }
}
