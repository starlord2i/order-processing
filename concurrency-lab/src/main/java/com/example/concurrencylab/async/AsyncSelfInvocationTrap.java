package com.example.concurrencylab.async;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Demonstrates the self-invocation trap.
 *
 * <p>Spring AOP builds a proxy around this bean. External calls hit the proxy,
 * which honors {@code @Async}. Calls through {@code this} hit the target object
 * directly, so {@code @Async} is ignored and the method runs on the caller thread.
 */
@Service
public class AsyncSelfInvocationTrap {

    /**
     * Looks async. It is only async when invoked through the Spring proxy
     * (another bean calling this method).
     */
    @Async("asyncExecutor")
    public CompletableFuture<String> taggedThread() {
        return CompletableFuture.completedFuture(Thread.currentThread().getName());
    }

    /**
     * Broken: {@code this.taggedThread()} does not go through the proxy.
     * The body runs on the HTTP thread; the returned future is already complete.
     */
    public String brokenSelfInvoke() {
        return taggedThread().join();
    }
}
