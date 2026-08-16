package com.example.concurrencylab.completable;

import com.example.concurrencylab.support.SimulatedWork;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CompletableFutureLabTest {

    @Autowired
    private CompletableFutureLab lab;

    @Autowired
    private SimulatedWork work;

    @Test
    void parallelIsMuchFasterThanSequential() {
        var sequential = lab.sequential("ORD-SEQ");
        var parallel = lab.parallel("ORD-PAR");

        assertThat(sequential.elapsedMs()).isGreaterThanOrEqualTo(work.delayMs() * 3 - 20);
        assertThat(parallel.elapsedMs()).isLessThan(work.delayMs() * 2 + 150);
        assertThat(parallel.elapsedMs()).isLessThan(sequential.elapsedMs());
        assertThat(parallel.steps()).allSatisfy(step -> assertThat(step.thread()).startsWith("cf-"));
    }

    @Test
    void thenComposeFlattensDependentAsyncCalls() {
        var result = lab.thenApplyVsThenCompose("ORD-C");

        assertThat(result.result()).contains("payment[ORD-C] then inventory[ORD-C]");
        assertThat(result.steps()).extracting("step").containsExactly("payment", "inventory");
    }

    @Test
    void thenApplyStaysOnCompletingThread_thenApplyAsyncHops() {
        var hops = lab.threadHops();

        assertThat(hops.hops()).anyMatch(h -> h.startsWith("supplyAsync=cf-"));
        assertThat(hops.hops()).anyMatch(h -> h.startsWith("thenApply=cf-"));
        assertThat(hops.hops()).anyMatch(h -> h.startsWith("thenApplyAsync=cf-"));
    }

    @Test
    void allOfJoinsIndependentResults() {
        var result = lab.allOf("ORD-ALL");

        assertThat(result.result()).contains("payment[ORD-ALL]");
        assertThat(result.result()).contains("inventory[ORD-ALL]");
        assertThat(result.result()).contains("fraud[ORD-ALL]");
        assertThat(result.elapsedMs()).isLessThan(work.delayMs() * 2 + 150);
    }

    @Test
    void exceptionallyRecoversAndHandleSeesSuccess() {
        var result = lab.recoverFromFailure();

        assertThat(result.recovered()).startsWith("FALLBACK");
        assertThat(result.recovered()).contains("payment declined");
        assertThat(result.handled()).isEqualTo("handle-ok:paid");
    }

    @Test
    void orTimeoutSurfacesTimeout() {
        assertThat(lab.timeoutTooSlow()).startsWith("timed-out");
    }

    @Test
    void supplyAsyncWithoutExecutorUsesCommonPool() {
        assertThat(lab.commonPoolThread()).contains("ForkJoinPool.commonPool");
        assertThat(lab.customPoolThread()).startsWith("cf-");
    }
}
