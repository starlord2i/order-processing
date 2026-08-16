package com.example.concurrencylab.async;

import com.example.concurrencylab.support.SimulatedWork;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Spring {@code @Async} methods. Rules that actually matter:
 *
 * <ul>
 *   <li>Must be {@code public} (proxy-based AOP).</li>
 *   <li>Must be called from <em>another Spring bean</em>. {@code this.foo()} skips the proxy.</li>
 *   <li>Useful return types: {@code void}, {@code Future}, {@code CompletableFuture}.</li>
 *   <li>The HTTP / caller thread only submits the work; the method body runs on {@code async-*}.</li>
 * </ul>
 */
@Service
public class AsyncMailService {

    private static final Logger log = LoggerFactory.getLogger(AsyncMailService.class);

    private final SimulatedWork work;
    private final AtomicInteger sent = new AtomicInteger();

    public AsyncMailService(SimulatedWork work) {
        this.work = work;
    }

    /**
     * Fire-and-forget. The caller cannot wait, cannot get a result, and exceptions
     * go to {@link com.example.concurrencylab.config.ExecutorConfig#getAsyncUncaughtExceptionHandler()}.
     */
    @Async("asyncExecutor")
    public void sendQuietly(String orderId) {
        log.info("sendQuietly start orderId={}", orderId);
        work.block("sendQuietly");
        sent.incrementAndGet();
        log.info("sendQuietly done orderId={}", orderId);
    }

    /**
     * Preferred @Async shape: the caller receives a CompletableFuture immediately
     * (incomplete). When the worker finishes, Spring completes that future.
     */
    @Async("asyncExecutor")
    public CompletableFuture<String> sendAndReport(String orderId) {
        log.info("sendAndReport start orderId={}", orderId);
        work.block("sendAndReport");
        sent.incrementAndGet();
        String summary = "mailed " + orderId + " on " + Thread.currentThread().getName();
        log.info("sendAndReport done {}", summary);
        return CompletableFuture.completedFuture(summary);
    }

    /**
     * Used by the uncaught-exception demo. Because the return type is void,
     * the failure never appears on a Future — only in the AsyncUncaughtExceptionHandler log.
     */
    @Async("asyncExecutor")
    public void failQuietly() {
        throw new IllegalStateException("SMTP down (void @Async — check the error handler log)");
    }

    public int sentCount() {
        return sent.get();
    }
}
