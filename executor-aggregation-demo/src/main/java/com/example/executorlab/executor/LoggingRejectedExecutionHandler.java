package com.example.executorlab.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;

/** Logs saturation, then delegates to a JDK rejection policy. */
public class LoggingRejectedExecutionHandler implements RejectedExecutionHandler {

    private static final Logger log = LoggerFactory.getLogger(LoggingRejectedExecutionHandler.class);

    private final RejectedExecutionHandler delegate;

    public LoggingRejectedExecutionHandler(RejectedExecutionHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public void rejectedExecution(Runnable task, ThreadPoolExecutor executor) {
        // BREAKPOINT #REJECTION — workers busy AND queue full
        log.error(
                "THREAD REJECTION on thread={} → task={} rejected; "
                        + "activeCount={} poolSize={} queueSize={} completedTasks={} shutdown={}",
                Thread.currentThread().getName(),
                task,
                executor.getActiveCount(),
                executor.getPoolSize(),
                executor.getQueue().size(),
                executor.getCompletedTaskCount(),
                executor.isShutdown());
        delegate.rejectedExecution(task, executor);
    }
}
