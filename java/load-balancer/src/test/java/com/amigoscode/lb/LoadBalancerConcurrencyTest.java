package com.amigoscode.lb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class LoadBalancerConcurrencyTest {

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void hammeringAllOperationsNeverThrowsOrCorrupts() throws Exception {
        LoadBalancer lb = new LoadBalancer(8, new RoundRobinSelection());
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<?>> tasks = new ArrayList<>();
        for (int t = 0; t < 10; t++) {
            tasks.add(pool.submit(() -> {
                for (int i = 0; i < 2_000; i++) {
                    String address = "10.0.0." + ThreadLocalRandom.current().nextInt(12);
                    lb.register(address);
                    try {
                        lb.get();
                    } catch (NoInstancesException momentarilyEmpty) {
                        // acceptable race with another thread's unregister
                    }
                    lb.unregister(address);
                }
                return null;
            }));
        }
        for (Future<?> task : tasks) {
            task.get();
        }
        pool.shutdown();
        assertThat(lb.size()).isBetween(0, 8);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void roundRobinExactlyEvenUnderConcurrentGets() throws Exception {
        LoadBalancer lb = new LoadBalancer(3, new RoundRobinSelection());
        lb.register("a");
        lb.register("b");
        lb.register("c");
        ConcurrentHashMap<String, AtomicInteger> counts = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<?>> tasks = new ArrayList<>();
        for (int t = 0; t < 6; t++) {
            tasks.add(pool.submit(() -> {
                for (int i = 0; i < 1_000; i++) {
                    counts.computeIfAbsent(lb.get(), k -> new AtomicInteger()).incrementAndGet();
                }
                return null;
            }));
        }
        for (Future<?> task : tasks) {
            task.get();
        }
        pool.shutdown();
        assertThat(counts.get("a").get()).isEqualTo(2_000);
        assertThat(counts.get("b").get()).isEqualTo(2_000);
        assertThat(counts.get("c").get()).isEqualTo(2_000);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void lastSlotRegisterRaceHasExactlyOneWinner() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        for (int round = 0; round < 2_000; round++) {
            LoadBalancer lb = new LoadBalancer(1);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> tasks = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                String address = "10.0.0." + t;
                tasks.add(pool.submit(() -> {
                    start.await();
                    return lb.register(address);
                }));
            }
            start.countDown();
            int accepted = 0;
            for (Future<Boolean> task : tasks) {
                if (task.get()) {
                    accepted++;
                }
            }
            assertThat(accepted).as("round %d", round).isEqualTo(1);
            assertThat(lb.size()).as("round %d", round).isEqualTo(1);
        }
        pool.shutdown();
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void roundRobinStrategyAloneIsExactlyEvenWithoutBalancerLock() throws Exception {
        RoundRobinSelection rr = new RoundRobinSelection();
        List<String> addresses = List.of("a", "b", "c");
        ConcurrentHashMap<String, AtomicInteger> counts = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<?>> tasks = new ArrayList<>();
        for (int t = 0; t < 6; t++) {
            tasks.add(pool.submit(() -> {
                for (int i = 0; i < 10_000; i++) {
                    counts.computeIfAbsent(rr.select(addresses), k -> new AtomicInteger())
                            .incrementAndGet();
                }
                return null;
            }));
        }
        for (Future<?> task : tasks) {
            task.get();
        }
        pool.shutdown();
        assertThat(counts.get("a").get()).isEqualTo(20_000);
        assertThat(counts.get("b").get()).isEqualTo(20_000);
        assertThat(counts.get("c").get()).isEqualTo(20_000);
    }
}
