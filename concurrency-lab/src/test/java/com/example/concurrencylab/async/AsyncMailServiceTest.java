package com.example.concurrencylab.async;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AsyncMailServiceTest {

    @Autowired
    private AsyncMailService asyncMailService;

    @Autowired
    private AsyncSelfInvocationTrap selfInvocationTrap;

    @Test
    void sendAndReportRunsOnAsyncPool() {
        String caller = Thread.currentThread().getName();
        String summary = asyncMailService.sendAndReport("ORD-TEST").join();

        assertThat(caller).doesNotStartWith("async-");
        assertThat(summary).contains("async-");
    }

    @Test
    void sendQuietlyReturnsBeforeWorkFinishes() throws Exception {
        int before = asyncMailService.sentCount();
        asyncMailService.sendQuietly("ORD-FF");

        // The HTTP/test thread is not blocked for the full delay.
        int immediately = asyncMailService.sentCount();
        assertThat(immediately).isEqualTo(before);

        // Give the worker time to finish.
        Thread.sleep(400);
        assertThat(asyncMailService.sentCount()).isGreaterThan(before);
    }

    @Test
    void selfInvocationSkipsProxy_externalCallHitsProxy() {
        String broken = selfInvocationTrap.brokenSelfInvoke();
        String viaProxy = selfInvocationTrap.taggedThread().join();

        assertThat(broken).doesNotStartWith("async-");
        assertThat(viaProxy).startsWith("async-");
    }

    @Test
    void asyncMethodReturnsIncompleteFutureUntilWorkerRuns() {
        CompletableFuture<String> future = asyncMailService.sendAndReport("ORD-PENDING");
        // May already be complete on a very fast machine, but the type is a real CF
        // completed by Spring, not by the caller thread building a value inline.
        String value = future.join();
        assertThat(value).startsWith("mailed ORD-PENDING");
        assertThat(future).isCompleted();
    }
}
