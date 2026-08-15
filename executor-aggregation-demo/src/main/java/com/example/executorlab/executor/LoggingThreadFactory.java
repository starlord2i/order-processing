package com.example.executorlab.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Named pool threads with explicit creation logging.
 * Cursor breakpoint: {@link #newThread(Runnable)} log line.
 */
public class LoggingThreadFactory implements ThreadFactory {

    private static final Logger log = LoggerFactory.getLogger(LoggingThreadFactory.class);

    private final String namePrefix;
    private final AtomicInteger sequence = new AtomicInteger(1);

    public LoggingThreadFactory(String namePrefix) {
        this.namePrefix = namePrefix;
    }

    @Override
    public Thread newThread(Runnable runnable) {
        String threadName = namePrefix + sequence.getAndIncrement();
        // BREAKPOINT #THREAD-CREATE — caller thread vs new worker name
        log.info("THREAD CREATION on caller={} → creating worker threadName={}",
                Thread.currentThread().getName(), threadName);

        Thread thread = new Thread(runnable, threadName);
        thread.setDaemon(false);
        thread.setUncaughtExceptionHandler((t, ex) ->
                log.error("Uncaught exception on pool thread {}: {}", t.getName(), ex.getMessage(), ex));
        return thread;
    }
}
