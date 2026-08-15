package com.example.executorlab;

import com.example.executorlab.executor.ObservableThreadPoolExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AggregationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("downstreamExecutor")
    private ObservableThreadPoolExecutor executor;

    @Test
    void aggregate_fansOutToThreeDownstreamServices() throws Exception {
        mockMvc.perform(post("/api/aggregate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"SKU-42\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value("SKU-42"))
                .andExpect(jsonPath("$.downstreamResults.length()").value(3))
                .andExpect(jsonPath("$.wallClockMs").isNumber())
                .andExpect(jsonPath("$.pool.corePoolSize").value(2));
    }

    @Test
    void poolEndpoint_returnsSnapshot() throws Exception {
        mockMvc.perform(get("/api/aggregate/pool"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxPoolSize").value(3))
                .andExpect(jsonPath("$.queueRemainingCapacity").isNumber());
    }

    @Test
    void saturate_rejectsWhenPoolAndQueueAreFull() throws Exception {
        // Wait for any leftover tasks from prior tests
        awaitIdle();

        mockMvc.perform(post("/api/aggregate/saturate")
                        .param("tasks", "8")
                        .param("sleepMs", "1500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(org.hamcrest.Matchers.lessThanOrEqualTo(5)))
                .andExpect(jsonPath("$.rejected").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        awaitIdle();
    }

    @Test
    void executor_exposesConfiguredBounds() {
        assertThat(executor.getCorePoolSize()).isEqualTo(2);
        assertThat(executor.getMaximumPoolSize()).isEqualTo(3);
        assertThat(executor.getQueue().remainingCapacity() + executor.getQueue().size()).isEqualTo(2);
    }

    private void awaitIdle() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger spins = new AtomicInteger();
        while (executor.getActiveCount() > 0 || !executor.getQueue().isEmpty()) {
            if (spins.incrementAndGet() > 100) {
                break;
            }
            TimeUnit.MILLISECONDS.sleep(50);
        }
        latch.countDown();
        assertThat(latch.await(1, TimeUnit.SECONDS)).isTrue();
    }
}
