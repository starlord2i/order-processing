package com.example.concurrencylab.completable;

import com.example.concurrencylab.support.SimulatedWork;
import com.example.concurrencylab.support.StepTrace;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * CompletableFuture is a callback pipeline on top of an {@link Executor}.
 *
 * <p>Contrast with {@link java.util.concurrent.Future}: {@code Future.get()} only blocks.
 * {@code CompletableFuture} lets you attach {@code thenApply} / {@code thenCompose} /
 * {@code thenCombine} / {@code exceptionally} without parking a thread for each step
 * (unless a step itself blocks, like our simulated I/O).
 */
@Service
public class CompletableFutureLab {

    private final Executor completableExecutor;
    private final SimulatedWork work;

    public CompletableFutureLab(
            @Qualifier("completableExecutor") ThreadPoolTaskExecutor completableExecutor,
            SimulatedWork work) {
        this.completableExecutor = completableExecutor;
        this.work = work;
    }

    /**
     * Each call waits for the previous. Wall clock ≈ 3 × delay.
     */
    public PipelineResult sequential(String orderId) {
        long start = System.nanoTime();
        List<StepTrace> steps = new CopyOnWriteArrayList<>();

        String result = payment(orderId, steps, start)
                .thenCompose(pay -> inventory(orderId, steps, start).thenApply(inv -> pay + " + " + inv))
                .thenCompose(soFar -> fraud(orderId, steps, start).thenApply(fr -> soFar + " + " + fr))
                .join();

        return new PipelineResult(result, elapsedMs(start), steps);
    }

    /**
     * Three independent futures start immediately. Wall clock ≈ 1 × delay
     * (the slowest of the three), not the sum.
     */
    public PipelineResult parallel(String orderId) {
        long start = System.nanoTime();
        List<StepTrace> steps = new CopyOnWriteArrayList<>();

        CompletableFuture<String> payment = payment(orderId, steps, start);
        CompletableFuture<String> inventory = inventory(orderId, steps, start);
        CompletableFuture<String> fraud = fraud(orderId, steps, start);

        String result = payment
                .thenCombine(inventory, (p, i) -> p + " + " + i)
                .thenCombine(fraud, (pi, f) -> pi + " + " + f)
                .join();

        return new PipelineResult(result, elapsedMs(start), steps);
    }

    /**
     * {@code thenApply} maps a value. {@code thenCompose} flattens
     * {@code CompletableFuture<CompletableFuture<U>>} — use it when the next
     * step is itself async (flatMap).
     */
    public ComposeResult thenApplyVsThenCompose(String orderId) {
        long start = System.nanoTime();
        List<StepTrace> steps = new CopyOnWriteArrayList<>();

        String composed = payment(orderId, steps, start)
                .thenCompose(pay -> inventory(orderId, steps, start)
                        .thenApply(inv -> pay + " then " + inv))
                .join();

        return new ComposeResult(composed, elapsedMs(start), steps);
    }

    /**
     * {@code thenApply} continues on the thread that completed the previous stage
     * <em>if that stage is still running when you attach the callback</em>.
     * If the future is already complete, {@code thenApply} runs on the caller thread.
     * {@code thenApplyAsync(..., executor)} always submits to that executor.
     */
    public ThreadHopResult threadHops() {
        List<String> hops = new ArrayList<>();
        hops.add("caller=" + Thread.currentThread().getName());

        String last = CompletableFuture.supplyAsync(() -> {
                    // Keep this stage in-flight so thenApply attaches before completion.
                    work.block("thread-hop-supply");
                    hops.add("supplyAsync=" + Thread.currentThread().getName());
                    return "ok";
                }, completableExecutor)
                .thenApply(value -> {
                    hops.add("thenApply=" + Thread.currentThread().getName());
                    return value;
                })
                .thenApplyAsync(value -> {
                    hops.add("thenApplyAsync=" + Thread.currentThread().getName());
                    return value;
                }, completableExecutor)
                .join();

        return new ThreadHopResult(last, hops);
    }

    /**
     * {@code allOf} completes when every future completes (successfully or not).
     * You still {@code join()} each child to collect values or surface errors.
     */
    public PipelineResult allOf(String orderId) {
        long start = System.nanoTime();
        List<StepTrace> steps = new CopyOnWriteArrayList<>();

        CompletableFuture<String> payment = payment(orderId, steps, start);
        CompletableFuture<String> inventory = inventory(orderId, steps, start);
        CompletableFuture<String> fraud = fraud(orderId, steps, start);

        CompletableFuture.allOf(payment, inventory, fraud).join();
        String result = payment.join() + " | " + inventory.join() + " | " + fraud.join();
        return new PipelineResult(result, elapsedMs(start), steps);
    }

    /**
     * {@code exceptionally} recovers: the pipeline succeeds with a fallback value.
     * {@code handle} sees both result and throwable in one callback.
     */
    public ErrorResult recoverFromFailure() {
        String recovered = CompletableFuture.<String>supplyAsync(() -> {
                    throw new IllegalStateException("payment declined");
                }, completableExecutor)
                .exceptionally(ex -> "FALLBACK (" + rootMessage(ex) + ")")
                .join();

        String handled = CompletableFuture.supplyAsync(() -> "paid", completableExecutor)
                .handle((value, ex) -> ex == null ? "handle-ok:" + value : "handle-err")
                .join();

        return new ErrorResult(recovered, handled);
    }

    /**
     * {@code orTimeout} completes the future exceptionally after the deadline.
     * The underlying task may still run unless you also cancel it.
     */
    public String timeoutTooSlow() {
        try {
            return CompletableFuture.supplyAsync(() -> {
                        work.block(work.delayMs() * 8, "timeout-task");
                        return "too-late";
                    }, completableExecutor)
                    .orTimeout(80, TimeUnit.MILLISECONDS)
                    .join();
        } catch (CompletionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof TimeoutException) {
                return "timed-out: " + cause.getClass().getSimpleName();
            }
            throw ex;
        }
    }

    /**
     * {@code supplyAsync(supplier)} with no executor uses {@code ForkJoinPool.commonPool()}.
     * Fine for tiny CPU work; a poor default for blocking I/O.
     */
    public String commonPoolThread() {
        return CompletableFuture.supplyAsync(() -> Thread.currentThread().getName()).join();
    }

    public String customPoolThread() {
        return CompletableFuture.supplyAsync(() -> Thread.currentThread().getName(), completableExecutor).join();
    }

    private CompletableFuture<String> payment(String orderId, List<StepTrace> steps, long start) {
        return CompletableFuture.supplyAsync(() -> {
            work.block("payment");
            steps.add(StepTrace.now("payment", start));
            return "payment[" + orderId + "]";
        }, completableExecutor);
    }

    private CompletableFuture<String> inventory(String orderId, List<StepTrace> steps, long start) {
        return CompletableFuture.supplyAsync(() -> {
            work.block("inventory");
            steps.add(StepTrace.now("inventory", start));
            return "inventory[" + orderId + "]";
        }, completableExecutor);
    }

    private CompletableFuture<String> fraud(String orderId, List<StepTrace> steps, long start) {
        return CompletableFuture.supplyAsync(() -> {
            work.block("fraud");
            steps.add(StepTrace.now("fraud", start));
            return "fraud[" + orderId + "]";
        }, completableExecutor);
    }

    private static String rootMessage(Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage();
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    public record PipelineResult(String result, long elapsedMs, List<StepTrace> steps) {
    }

    public record ComposeResult(String result, long elapsedMs, List<StepTrace> steps) {
    }

    public record ThreadHopResult(String result, List<String> hops) {
    }

    public record ErrorResult(String recovered, String handled) {
    }
}
