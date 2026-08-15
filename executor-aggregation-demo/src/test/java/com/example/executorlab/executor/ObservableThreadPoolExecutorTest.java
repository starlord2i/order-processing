package com.example.executorlab.executor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ObservableThreadPoolExecutorTest {

    private ObservableThreadPoolExecutor executor;

    @AfterEach
    void tearDown() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Test
    void runsTaskOnNamedPoolThread() throws Exception {
        executor = newExecutor(1, 1, 1);
        AtomicReference<String> workerName = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        executor.execute(() -> {
            workerName.set(Thread.currentThread().getName());
            done.countDown();
        });

        assertThat(done.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(workerName.get()).startsWith("test-pool-");
    }

    @Test
    void rejectsWhenSaturated_withAbortPolicy() {
        executor = newExecutor(1, 1, 1);
        CountDownLatch block = new CountDownLatch(1);

        // Fill the single worker
        executor.execute(() -> await(block));
        // Fill the single queue slot
        executor.execute(() -> { });

        assertThatThrownBy(() -> executor.execute(() -> { }))
                .isInstanceOf(java.util.concurrent.RejectedExecutionException.class);

        block.countDown();
    }

    @Test
    void snapshotReflectsActiveWork() throws Exception {
        executor = newExecutor(1, 1, 1);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean ran = new AtomicBoolean();

        executor.execute(() -> {
            ran.set(true);
            started.countDown();
            await(release);
        });

        assertThat(started.await(2, TimeUnit.SECONDS)).isTrue();
        ObservableThreadPoolExecutor.PoolSnapshot snap = executor.snapshot();
        assertThat(snap.activeCount()).isEqualTo(1);
        assertThat(snap.poolSize()).isEqualTo(1);

        release.countDown();
        assertThat(ran.get()).isTrue();
    }

    private static ObservableThreadPoolExecutor newExecutor(int core, int max, int queue) {
        return new ObservableThreadPoolExecutor(
                core,
                max,
                60,
                TimeUnit.SECONDS,
                new LoggingBlockingQueue<>(queue),
                new LoggingThreadFactory("test-pool-"),
                new LoggingRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.AbortPolicy()));
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
