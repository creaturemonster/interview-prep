package com.amigoscode.lb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoadBalancerTest {

    @Test
    void projectIsWiredUp() {
        assertThat(LoadBalancer.class).isNotNull();
    }

    // ---- Task 1: register ----

    @Test
    void registersAnAddress() {
        LoadBalancer lb = new LoadBalancer(10);
        assertThat(lb.register("10.0.0.1")).isTrue();
        assertThat(lb.size()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void capacityMustBePositive(int capacity) {
        assertThatThrownBy(() -> new LoadBalancer(capacity))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void registerReturnsFalseWhenFull() {
        LoadBalancer lb = new LoadBalancer(2);
        assertThat(lb.register("a")).isTrue();
        assertThat(lb.register("b")).isTrue();
        assertThat(lb.register("c")).isFalse();
        assertThat(lb.size()).isEqualTo(2);
    }

    @Test
    void duplicateRegisterReturnsFalseAndKeepsSize() {
        LoadBalancer lb = new LoadBalancer(10);
        assertThat(lb.register("a")).isTrue();
        assertThat(lb.register("a")).isFalse();
        assertThat(lb.size()).isEqualTo(1);
    }

    @Test
    void registerNullThrowsNullPointerException() {
        LoadBalancer lb = new LoadBalancer(10);
        assertThatThrownBy(() -> lb.register(null)).isInstanceOf(NullPointerException.class);
        assertThat(lb.size()).isZero();
    }

    // ---- Task 2: unregister ----

    @Test
    void unregisterUnknownReturnsFalse() {
        LoadBalancer lb = new LoadBalancer(10);
        assertThat(lb.unregister("missing")).isFalse();
    }

    @Test
    void unregisterPresentReturnsTrueAndShrinks() {
        LoadBalancer lb = new LoadBalancer(10);
        lb.register("a");
        lb.register("b");
        assertThat(lb.unregister("a")).isTrue();
        assertThat(lb.size()).isEqualTo(1);
        assertThat(lb.unregister("a")).isFalse();
    }

    @Test
    void unregisterFreesCapacity() {
        LoadBalancer lb = new LoadBalancer(1);
        lb.register("a");
        assertThat(lb.register("b")).isFalse();
        assertThat(lb.unregister("a")).isTrue();
        assertThat(lb.register("b")).isTrue();
    }

    // ---- Task 3: get (random by default) ----

    @Test
    void getOnEmptyThrowsNoInstancesException() {
        LoadBalancer lb = new LoadBalancer(10);
        assertThatThrownBy(lb::get).isInstanceOf(NoInstancesException.class);
        assertThat(NoInstancesException.class.getSuperclass()).isEqualTo(RuntimeException.class);
    }

    @Test
    void getReturnsOnlyRegisteredAndEventuallyAll() {
        LoadBalancer lb = new LoadBalancer(10);
        lb.register("a");
        lb.register("b");
        lb.register("c");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            String got = lb.get();
            assertThat(got).isIn("a", "b", "c");
            seen.add(got);
        }
        assertThat(seen).containsExactlyInAnyOrder("a", "b", "c");
    }

    @Test
    void getAfterUnregisteringAllThrows() {
        LoadBalancer lb = new LoadBalancer(10);
        lb.register("a");
        lb.unregister("a");
        assertThatThrownBy(lb::get).isInstanceOf(NoInstancesException.class);
    }

    // ---- Task 4: strategy ----

    @Test
    void nullStrategyThrowsNullPointerException() {
        assertThatThrownBy(() -> new LoadBalancer(10, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void roundRobinCyclesInRegistrationOrderAndWraps() {
        LoadBalancer lb = new LoadBalancer(10, new RoundRobinSelection());
        lb.register("a");
        lb.register("b");
        lb.register("c");
        assertThat(java.util.List.of(lb.get(), lb.get(), lb.get(), lb.get(), lb.get()))
                .containsExactly("a", "b", "c", "a", "b");
    }

    @Test
    void roundRobinAdaptsWhenAddressLeavesMidCycle() {
        LoadBalancer lb = new LoadBalancer(10, new RoundRobinSelection());
        lb.register("a");
        lb.register("b");
        lb.register("c");
        assertThat(lb.get()).isEqualTo("a");
        lb.unregister("b");
        assertThat(java.util.List.of(lb.get(), lb.get(), lb.get()))
                .containsExactly("c", "a", "c");
    }

    @Test
    void roundRobinFollowsRegistrationOrderNotHashOrder() {
        LoadBalancer lb = new LoadBalancer(10, new RoundRobinSelection());
        lb.register("10.0.0.3");
        lb.register("10.0.0.1");
        lb.register("10.0.0.2");
        assertThat(java.util.List.of(lb.get(), lb.get(), lb.get()))
                .containsExactly("10.0.0.3", "10.0.0.1", "10.0.0.2");
    }
}
