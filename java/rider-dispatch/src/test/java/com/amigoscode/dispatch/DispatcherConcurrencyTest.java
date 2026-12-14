package com.amigoscode.dispatch;

import com.amigoscode.dispatch.AssignmentResult.Assigned;
import com.amigoscode.dispatch.AssignmentResult.NoRiderAvailable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Task 4: real concurrency test with an ExecutorService and a CountDownLatch start gate. */
class DispatcherConcurrencyTest {

    static final Location RESTAURANT = new Location(52.5200, 13.4050);
    static final Clock NOON = Clock.fixed(Instant.parse("2026-09-30T12:00:00Z"), ZoneOffset.UTC);

    static Dispatcher withRiders(int count) {
        ShiftSchedule schedule = new ShiftSchedule();
        List<Rider> riders = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Rider r = new Rider("r" + i, new Location(52.52 + i * 0.001, 13.4050));
            riders.add(r);
            schedule.addShift(r.id(), LocalTime.MIN, LocalTime.MAX);
        }
        return new Dispatcher(riders, schedule, NOON);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void thousandOrdersFiftyRiders() throws Exception {
        Dispatcher d = withRiders(50);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<AssignmentResult>> futures = new ArrayList<>();
            for (int i = 0; i < 1_000; i++) {
                Order o = new Order("o" + i, RESTAURANT);
                futures.add(pool.submit(() -> { start.await(); return d.assign(o); }));
            }
            start.countDown();
            List<AssignmentResult> results = new ArrayList<>();
            for (Future<AssignmentResult> f : futures) results.add(f.get());
            List<Assigned> assigned = results.stream().filter(Assigned.class::isInstance)
                    .map(Assigned.class::cast).toList();
            assertThat(assigned).hasSize(50);
            assertThat(assigned.stream().map(a -> a.rider().id()).distinct()).hasSize(50);
            assertThat(results.stream().filter(NoRiderAvailable.class::isInstance)).hasSize(950);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void sameOrderFromEightThreadsAssignedOnce() throws Exception {
        Dispatcher d = withRiders(8);
        Order order = new Order("o1", RESTAURANT);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<AssignmentResult>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                futures.add(pool.submit(() -> { start.await(); return d.assign(order); }));
            }
            start.countDown();
            int assigned = 0, rejected = 0;
            for (Future<AssignmentResult> f : futures) {
                try { f.get(); assigned++; }
                catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(IllegalStateException.class);
                    rejected++;
                }
            }
            assertThat(assigned).isEqualTo(1);
            assertThat(rejected).isEqualTo(7);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void assignCompleteLoopNeverDoubleBooks() throws Exception {
        Dispatcher d = withRiders(5);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                int thread = t;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 500; i++) {
                        Order o = new Order("t" + thread + "-" + i, RESTAURANT);
                        if (d.assign(o) instanceof Assigned) {
                            assertThat(d.complete(o.id())).isTrue();
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) f.get();
            for (int i = 0; i < 5; i++) assertThat(d.isBusy("r" + i)).isFalse();
        } finally {
            pool.shutdownNow();
        }
    }
}
