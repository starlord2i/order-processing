package com.example.executorlab.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Custom ThreadPoolExecutor with lifecycle hooks for submission / start / end / termination.
 */
public class ObservableThreadPoolExecutor extends ThreadPoolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ObservableThreadPoolExecutor.class);

    private final AtomicLong submitted = new AtomicLong();

    public ObservableThreadPoolExecutor(
            int corePoolSize,
            int maximumPoolSize,
            long keepAliveTime,
            TimeUnit unit,
            BlockingQueue<Runnable> workQueue,
            ThreadFactory threadFactory,
            RejectedExecutionHandler handler) {
        super(corePoolSize, maximumPoolSize, keepAliveTime, unit, workQueue, threadFactory, handler);
        log.info(
                "ObservableThreadPoolExecutor constructed on thread={} core={} max={} queueCap={} keepAlive={}s",
                Thread.currentThread().getName(),
                corePoolSize,
                maximumPoolSize,
                workQueue.remainingCapacity(),
                unit.toSeconds(keepAliveTime));
    }

    @Override
    public void execute(Runnable command) {
        long submissionId = submitted.incrementAndGet();
        // BREAKPOINT #TASK-SUBMIT — almost always on http-nio-* (caller) thread
        log.info(
                "TASK SUBMISSION #{} on thread={} → active={} poolSize={} queueSize={} completed={}",
                submissionId,
                Thread.currentThread().getName(),
                getActiveCount(),
                getPoolSize(),
                getQueue().size(),
                getCompletedTaskCount());
        super.execute(command);
    }

    @Override
    protected void beforeExecute(Thread worker, Runnable task) {
        // BREAKPOINT #TASK-START — running on a pool worker
        log.info(
                "TASK EXECUTION START on thread={} → worker={} active={} queueSize={}",
                Thread.currentThread().getName(),
                worker.getName(),
                getActiveCount(),
                getQueue().size());
        super.beforeExecute(worker, task);
    }

    @Override
    protected void afterExecute(Runnable task, Throwable error) {
        try {
            if (error != null) {
                log.error("TASK EXECUTION END (FAILED) on thread={} → {}",
                        Thread.currentThread().getName(), error.toString());
            } else {
                // BREAKPOINT #TASK-END
                log.info(
                        "TASK EXECUTION END on thread={} → active={} queueSize={} completed={}",
                        Thread.currentThread().getName(),
                        getActiveCount(),
                        getQueue().size(),
                        getCompletedTaskCount());
            }
        } finally {
            super.afterExecute(task, error);
        }
    }

    @Override
    protected void terminated() {
        log.info("POOL TERMINATED on thread={} submitted={} completed={}",
                Thread.currentThread().getName(), submitted.get(), getCompletedTaskCount());
        super.terminated();
    }

    public PoolSnapshot snapshot() {
        return new PoolSnapshot(
                getCorePoolSize(),
                getMaximumPoolSize(),
                getPoolSize(),
                getActiveCount(),
                getQueue().size(),
                getQueue().remainingCapacity(),
                getCompletedTaskCount(),
                submitted.get(),
                isShutdown(),
                isTerminated());
    }

    public record PoolSnapshot(
            int corePoolSize,
            int maxPoolSize,
            int poolSize,
            int activeCount,
            int queueSize,
            int queueRemainingCapacity,
            long completedTaskCount,
            long submittedTaskCount,
            boolean shutdown,
            boolean terminated) {
    }
}
