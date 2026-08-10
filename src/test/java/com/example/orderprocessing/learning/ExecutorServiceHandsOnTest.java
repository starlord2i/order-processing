package com.example.orderprocessing.learning;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Hands-on ExecutorService lab for Cursor IDE.
 *
 * HOW TO USE IN CURSOR:
 * 1. Open this file.
 * 2. Click the Run / Debug icon above each {@code @Test} method (or above the class).
 * 3. Watch the Test Results / Debug Console output.
 * 4. For deeper learning: set a breakpoint inside a submitted lambda, then Debug that test
 *    and inspect {@code Thread.currentThread().getName()} in the Variables panel.
 *
 * Run all from terminal:
 *   ./mvnw -Dtest=ExecutorServiceHandsOnTest test
 *
 * Run one example:
 *   ./mvnw -Dtest=ExecutorServiceHandsOnTest#step1_createFixedPoolAndSeeWorkerThreadNames test
 */
class ExecutorServiceHandsOnTest {

    private ExecutorService pool;

    @AfterEach
    void tearDown() throws InterruptedException {
        if (pool != null) {
            pool.shutdownNow();
            pool.awaitTermination(2, TimeUnit.SECONDS);
        }
    }

    @Test
    @DisplayName("Step 1 — Create a fixed pool and see worker thread names")
    void step1_createFixedPoolAndSeeWorkerThreadNames() throws Exception {
        // 3 reusable worker threads (like 3 cashiers)
        pool = Executors.newFixedThreadPool(3);

        System.out.println("main/test thread = " + Thread.currentThread().getName());

        Set<String> workerNames = ConcurrentHashMap.newKeySet();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {
            int jobId = i;
            futures.add(pool.submit(() -> {
                String name = Thread.currentThread().getName();
                workerNames.add(name);
                System.out.println("  job-" + jobId + " running on " + name);
                sleep(100);
            }));
        }

        for (Future<?> f : futures) {
            f.get(); // wait until that job finishes
        }

        System.out.println("unique workers used = " + workerNames);

        // 6 jobs, but only 3 worker threads exist and get reused
        assertThat(workerNames).hasSize(3);
        assertThat(workerNames).allMatch(n -> n.startsWith("pool-"));
    }

    @Test
    @DisplayName("Step 2 — Queueing: more tasks than threads")
    void step2_extraTasksWaitInTheQueue() throws Exception {
        pool = Executors.newFixedThreadPool(2);

        AtomicInteger running = new AtomicInteger();
        AtomicInteger maxSeenRunning = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 1; i <= 5; i++) {
            int jobId = i;
            futures.add(pool.submit(() -> {
                int now = running.incrementAndGet();
                maxSeenRunning.updateAndGet(prev -> Math.max(prev, now));
                System.out.println("START job-" + jobId + " (currently running=" + now + ")");
                sleep(200);
                running.decrementAndGet();
                System.out.println("DONE  job-" + jobId);
            }));
        }

        for (Future<?> f : futures) {
            f.get();
        }

        System.out.println("max concurrent workers observed = " + maxSeenRunning.get());

        // Even with 5 submitted jobs, at most 2 run at once (pool size)
        assertThat(maxSeenRunning.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("Step 3 — Future is a ticket for the result")
    void step3_futureIsATicketForTheResult() throws Exception {
        pool = Executors.newFixedThreadPool(2);

        // submit(Callable) returns Future<T>
        Future<String> ticket = pool.submit(() -> {
            System.out.println("computing on " + Thread.currentThread().getName());
            sleep(150);
            return "ORDER-42-AUTHORIZED";
        });

        System.out.println("submitted! isDone before get()? " + ticket.isDone());
        // get() blocks the CURRENT thread until the worker finishes
        String result = ticket.get(2, TimeUnit.SECONDS);
        System.out.println("collected result = " + result);
        System.out.println("isDone after get()? " + ticket.isDone());

        assertThat(result).isEqualTo("ORDER-42-AUTHORIZED");
        assertThat(ticket.isDone()).isTrue();
    }

    @Test
    @DisplayName("Step 4 — Worker exceptions are wrapped in ExecutionException")
    void step4_workerFailuresAreWrappedInExecutionException() {
        pool = Executors.newSingleThreadExecutor();

        Future<?> boom = pool.submit(() -> {
            throw new IllegalStateException("payment service down");
        });

        // The failure does NOT crash this test thread automatically.
        // It is stored inside the Future until you call get().
        assertThatThrownBy(boom::get)
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(IllegalStateException.class)
                .cause()
                .hasMessage("payment service down");

        System.out.println("Tip: always unwrap with ex.getCause() when handling Future failures");
    }

    @Test
    @DisplayName("Step 5 — Shutdown stops new work and lets running work finish")
    void step5_shutdownStopsAcceptingNewTasks() throws Exception {
        pool = Executors.newFixedThreadPool(2);

        Future<String> accepted = pool.submit(() -> {
            sleep(100);
            return "accepted-before-shutdown";
        });

        pool.shutdown(); // no more new tasks allowed
        System.out.println("isShutdown=" + pool.isShutdown());

        assertThatThrownBy(() -> pool.submit(() -> "too-late"))
                .isInstanceOf(java.util.concurrent.RejectedExecutionException.class);

        assertThat(accepted.get()).isEqualTo("accepted-before-shutdown");
        assertThat(pool.awaitTermination(2, TimeUnit.SECONDS)).isTrue();
        System.out.println("isTerminated=" + pool.isTerminated());
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }
}
