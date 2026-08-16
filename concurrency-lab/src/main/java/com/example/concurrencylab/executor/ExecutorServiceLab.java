package com.example.concurrencylab.executor;

import com.example.concurrencylab.support.SimulatedWork;
import com.example.concurrencylab.support.StepTrace;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Direct JDK {@link ExecutorService} usage — no Spring {@code @Async} here.
 *
 * <p>You own the lifecycle: submit work, wait on {@link Future}, shut down the pool
 * (Spring calls {@code shutdown} via {@code destroyMethod} on the beans).
 */
@Service
public class ExecutorServiceLab {

    private final ExecutorService fixedExecutor;
    private final ExecutorService tinyExecutor;
    private final SimulatedWork work;

    public ExecutorServiceLab(
            @Qualifier("fixedExecutor") ExecutorService fixedExecutor,
            @Qualifier("tinyExecutor") ExecutorService tinyExecutor,
            SimulatedWork work) {
        this.fixedExecutor = fixedExecutor;
        this.tinyExecutor = tinyExecutor;
        this.work = work;
    }

    /**
     * {@code submit} returns a Future immediately. The HTTP thread is free until
     * {@code future.get()}, which <em>blocks</em> that thread until the worker finishes.
     */
    public SubmitResult submitAndGet() throws InterruptedException, ExecutionException {
        long start = System.nanoTime();
        String caller = Thread.currentThread().getName();

        Future<String> future = fixedExecutor.submit(() -> {
            work.block("executor-submit");
            return Thread.currentThread().getName();
        });

        String workerThread = future.get();
        long elapsedMs = elapsedMs(start);
        return new SubmitResult(caller, workerThread, elapsedMs, future.isDone());
    }

    /**
     * {@code invokeAll} runs many Callables and waits until every Future is done.
     * With 3 workers and 3 tasks of ~delayMs, wall time should be ~1× delay, not 3×.
     */
    public InvokeAllResult invokeAllParallel() throws InterruptedException {
        long start = System.nanoTime();
        List<Callable<StepTrace>> tasks = List.of(
                () -> runLabeled("task-A", start),
                () -> runLabeled("task-B", start),
                () -> runLabeled("task-C", start));

        List<Future<StepTrace>> futures = fixedExecutor.invokeAll(tasks);
        List<StepTrace> traces = new ArrayList<>();
        for (Future<StepTrace> future : futures) {
            try {
                traces.add(future.get());
            } catch (ExecutionException ex) {
                throw new IllegalStateException(ex.getCause());
            }
        }
        return new InvokeAllResult(elapsedMs(start), traces);
    }

    /**
     * {@code Future.get(timeout)} fails if the worker is slower than the timeout.
     * The task itself is <em>not</em> cancelled unless you also call {@code cancel(true)}.
     */
    public String getWithShortTimeout() throws InterruptedException, ExecutionException, TimeoutException {
        Future<String> future = fixedExecutor.submit(() -> {
            work.block(work.delayMs() * 4, "slow-task");
            return "finished";
        });
        return future.get(50, TimeUnit.MILLISECONDS);
    }

    /**
     * tinyExecutor: 1 thread + queue of 1. First task runs, second queues, third is rejected.
     */
    public RejectionResult demonstrateRejection() {
        List<String> accepted = new ArrayList<>();
        String rejected = null;
        Runnable blocker = () -> work.block(400, "tiny-block");

        try {
            tinyExecutor.execute(blocker);
            accepted.add("task-1-running-or-queued");
            tinyExecutor.execute(blocker);
            accepted.add("task-2-running-or-queued");
            tinyExecutor.execute(blocker);
            accepted.add("task-3-unexpectedly-accepted");
        } catch (RejectedExecutionException ex) {
            rejected = ex.getClass().getSimpleName() + ": " + ex.getMessage();
        }
        return new RejectionResult(accepted, rejected);
    }

    private StepTrace runLabeled(String label, long start) {
        work.block("invokeAll-" + label);
        return StepTrace.now(label, start);
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    public record SubmitResult(String callerThread, String workerThread, long elapsedMs, boolean done) {
    }

    public record InvokeAllResult(long elapsedMs, List<StepTrace> tasks) {
    }

    public record RejectionResult(List<String> accepted, String rejected) {
    }
}
