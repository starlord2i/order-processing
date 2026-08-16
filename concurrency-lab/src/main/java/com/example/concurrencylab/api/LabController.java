package com.example.concurrencylab.api;

import com.example.concurrencylab.api.dto.LabResponse;
import com.example.concurrencylab.async.AsyncMailService;
import com.example.concurrencylab.async.AsyncSelfInvocationTrap;
import com.example.concurrencylab.completable.CompletableFutureLab;
import com.example.concurrencylab.executor.ExecutorServiceLab;
import com.example.concurrencylab.support.StepTrace;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * Hit these endpoints and watch the {@code [%thread]} column in the logs.
 * HTTP always starts on {@code http-nio-8081-exec-*}; worker pools are
 * {@code fixed-*}, {@code async-*}, {@code cf-*}, or {@code tiny-worker}.
 */
@RestController
@RequestMapping("/lab")
public class LabController {

    private final ExecutorServiceLab executorServiceLab;
    private final AsyncMailService asyncMailService;
    private final AsyncSelfInvocationTrap selfInvocationTrap;
    private final CompletableFutureLab completableFutureLab;

    public LabController(
            ExecutorServiceLab executorServiceLab,
            AsyncMailService asyncMailService,
            AsyncSelfInvocationTrap selfInvocationTrap,
            CompletableFutureLab completableFutureLab) {
        this.executorServiceLab = executorServiceLab;
        this.asyncMailService = asyncMailService;
        this.selfInvocationTrap = selfInvocationTrap;
        this.completableFutureLab = completableFutureLab;
    }

    @GetMapping
    public Map<String, Object> index() {
        return Map.of(
                "title", "Concurrency lab — ExecutorService, @Async, CompletableFuture",
                "try", List.of(
                        "GET /lab/executor/submit",
                        "GET /lab/executor/invoke-all",
                        "GET /lab/executor/timeout",
                        "GET /lab/executor/rejection",
                        "GET /lab/async/fire-and-forget?orderId=ORD-1",
                        "GET /lab/async/future?orderId=ORD-1",
                        "GET /lab/async/self-invocation",
                        "GET /lab/cf/sequential?orderId=ORD-1",
                        "GET /lab/cf/parallel?orderId=ORD-1",
                        "GET /lab/cf/compose?orderId=ORD-1",
                        "GET /lab/cf/hops",
                        "GET /lab/cf/all-of?orderId=ORD-1",
                        "GET /lab/cf/errors",
                        "GET /lab/cf/timeout",
                        "GET /lab/cf/pools"));
    }

    @GetMapping("/executor/submit")
    public LabResponse submit() throws ExecutionException, InterruptedException {
        long start = System.nanoTime();
        var result = executorServiceLab.submitAndGet();
        return response(
                "executor-submit",
                start,
                result,
                List.of(),
                "submit() returns a Future immediately; get() blocks this HTTP thread until the fixed-* worker finishes.");
    }

    @GetMapping("/executor/invoke-all")
    public LabResponse invokeAll() throws InterruptedException {
        long start = System.nanoTime();
        var result = executorServiceLab.invokeAllParallel();
        return response(
                "executor-invoke-all",
                start,
                result,
                result.tasks(),
                "Three tasks on a 3-thread pool run together. elapsedMs should be close to one delay, not three.");
    }

    @GetMapping("/executor/timeout")
    public LabResponse timeout() {
        long start = System.nanoTime();
        String outcome;
        try {
            outcome = executorServiceLab.getWithShortTimeout();
        } catch (TimeoutException ex) {
            outcome = "TimeoutException — Future.get(50ms) expired; the worker may still be running";
        } catch (Exception ex) {
            outcome = ex.getClass().getSimpleName() + ": " + ex.getMessage();
        }
        return response(
                "executor-timeout",
                start,
                outcome,
                List.of(),
                "Future has no callback chain. Timeouts are polling-style via get(timeout).");
    }

    @GetMapping("/executor/rejection")
    public LabResponse rejection() {
        long start = System.nanoTime();
        var result = executorServiceLab.demonstrateRejection();
        return response(
                "executor-rejection",
                start,
                result,
                List.of(),
                "tinyExecutor is 1 thread + queue of 1 + AbortPolicy. The third execute() is rejected.");
    }

    @GetMapping("/async/fire-and-forget")
    public LabResponse fireAndForget(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        asyncMailService.sendQuietly(orderId);
        return response(
                "async-void",
                start,
                Map.of("accepted", true, "sentCountMayStillBeZero", asyncMailService.sentCount()),
                List.of(StepTrace.now("returned-to-http", start)),
                "HTTP returns before the mail worker finishes. sentCount is often still 0 on this response.");
    }

    @GetMapping("/async/future")
    public LabResponse asyncFuture(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        CompletableFuture<String> future = asyncMailService.sendAndReport(orderId);
        String summary = future.join();
        return response(
                "async-completable-future",
                start,
                summary,
                List.of(),
                "Spring returns an incomplete CompletableFuture; join() waits. The work thread is async-*, not the HTTP thread.");
    }

    @GetMapping("/async/self-invocation")
    public LabResponse selfInvocation() {
        long start = System.nanoTime();
        String broken = selfInvocationTrap.brokenSelfInvoke();
        String viaProxy = selfInvocationTrap.taggedThread().join();
        return response(
                "async-self-invocation",
                start,
                Map.of(
                        "this.taggedThread()", broken,
                        "proxy.taggedThread()", viaProxy,
                        "httpThread", Thread.currentThread().getName()),
                List.of(),
                "this.taggedThread() runs on the HTTP thread (@Async ignored). Calling taggedThread() from this controller hits the proxy, so the thread is async-*.");
    }

    @GetMapping("/async/fail-quietly")
    public LabResponse failQuietly() {
        long start = System.nanoTime();
        asyncMailService.failQuietly();
        return response(
                "async-void-exception",
                start,
                "HTTP 200 — the exception is logged by AsyncUncaughtExceptionHandler, not returned here",
                List.of(),
                "Prefer @Async methods that return CompletableFuture so callers can exceptionally() / handle().");
    }

    @GetMapping("/cf/sequential")
    public LabResponse sequential(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        var result = completableFutureLab.sequential(orderId);
        return response(
                "cf-sequential",
                start,
                result.result(),
                result.steps(),
                "thenCompose chains dependent stages. elapsedMs ≈ 3 × lab.delay-ms.");
    }

    @GetMapping("/cf/parallel")
    public LabResponse parallel(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        var result = completableFutureLab.parallel(orderId);
        return response(
                "cf-parallel",
                start,
                result.result(),
                result.steps(),
                "thenCombine joins independent futures. elapsedMs ≈ 1 × lab.delay-ms. Compare with /lab/cf/sequential.");
    }

    @GetMapping("/cf/compose")
    public LabResponse compose(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        var result = completableFutureLab.thenApplyVsThenCompose(orderId);
        return response(
                "cf-then-compose",
                start,
                result.result(),
                result.steps(),
                "thenApply: T -> U. thenCompose: T -> CompletableFuture<U> (flatMap). Use compose when the next call is async.");
    }

    @GetMapping("/cf/hops")
    public LabResponse hops() {
        long start = System.nanoTime();
        var result = completableFutureLab.threadHops();
        return response(
                "cf-thread-hops",
                start,
                result,
                List.of(),
                "thenApply runs on the completing thread if the previous stage is still in flight; if it already finished, thenApply runs on the caller. thenApplyAsync(executor) always hops.");
    }

    @GetMapping("/cf/all-of")
    public LabResponse allOf(@RequestParam(defaultValue = "ORD-1") String orderId) {
        long start = System.nanoTime();
        var result = completableFutureLab.allOf(orderId);
        return response(
                "cf-all-of",
                start,
                result.result(),
                result.steps(),
                "allOf waits for every stage. It yields Void — join each child to read values.");
    }

    @GetMapping("/cf/errors")
    public LabResponse errors() {
        long start = System.nanoTime();
        var result = completableFutureLab.recoverFromFailure();
        return response(
                "cf-errors",
                start,
                result,
                List.of(),
                "exceptionally recovers a failed stage. handle sees (value, throwable) together.");
    }

    @GetMapping("/cf/timeout")
    public LabResponse cfTimeout() {
        long start = System.nanoTime();
        String result = completableFutureLab.timeoutTooSlow();
        return response(
                "cf-timeout",
                start,
                result,
                List.of(),
                "orTimeout completes the future with TimeoutException. The worker may still run unless you cancel it.");
    }

    @GetMapping("/cf/pools")
    public LabResponse pools() {
        long start = System.nanoTime();
        return response(
                "cf-pools",
                start,
                Map.of(
                        "supplyAsync-no-executor", completableFutureLab.commonPoolThread(),
                        "supplyAsync-completableExecutor", completableFutureLab.customPoolThread()),
                List.of(),
                "No executor → ForkJoinPool.commonPool() (often ForkJoinPool.commonPool-worker-*). Custom executor → cf-*.");
    }

    private LabResponse response(
            String demo,
            long start,
            Object result,
            List<StepTrace> steps,
            String explanation) {
        return new LabResponse(
                demo,
                (System.nanoTime() - start) / 1_000_000,
                Thread.currentThread().getName(),
                result,
                steps,
                explanation);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("ok");
    }
}
