package com.example.concurrencylab.executor;

import com.example.concurrencylab.support.SimulatedWork;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ExecutorServiceLabTest {

    @Autowired
    private ExecutorServiceLab lab;

    @Autowired
    private SimulatedWork work;

    @Test
    void submitRunsOnFixedPoolNotCaller() throws Exception {
        var result = lab.submitAndGet();

        assertThat(result.callerThread()).doesNotStartWith("fixed-");
        assertThat(result.workerThread()).startsWith("fixed-");
        assertThat(result.done()).isTrue();
        assertThat(result.elapsedMs()).isGreaterThanOrEqualTo(work.delayMs() - 5);
    }

    @Test
    void invokeAllRunsThreeTasksInParallel() throws Exception {
        var result = lab.invokeAllParallel();

        assertThat(result.tasks()).hasSize(3);
        assertThat(result.tasks()).allSatisfy(task -> assertThat(task.thread()).startsWith("fixed-"));
        // Sequential would be ~3 * delay. Parallel on 3 threads stays near 1 * delay.
        assertThat(result.elapsedMs()).isLessThan(work.delayMs() * 2 + 150);
    }

    @Test
    void getTimeoutExpiresBeforeSlowTask() {
        assertThatThrownBy(() -> lab.getWithShortTimeout())
                .isInstanceOf(TimeoutException.class);
    }

    @Test
    void tinyPoolRejectsWhenSaturated() {
        var result = lab.demonstrateRejection();

        assertThat(result.accepted()).hasSize(2);
        assertThat(result.rejected()).contains("RejectedExecutionException");
    }
}
