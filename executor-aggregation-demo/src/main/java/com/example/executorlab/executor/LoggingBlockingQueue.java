package com.example.executorlab.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Logs every successful (and failed) offer into the work queue.
 * ThreadPoolExecutor calls {@link #offer(Object)} when deciding enqueue vs grow pool vs reject.
 */
public class LoggingBlockingQueue<E> extends ArrayBlockingQueue<E> {

    private static final Logger log = LoggerFactory.getLogger(LoggingBlockingQueue.class);

    public LoggingBlockingQueue(int capacity) {
        super(capacity);
    }

    @Override
    public boolean offer(E element) {
        // BREAKPOINT #QUEUE-INSERT
        boolean accepted = super.offer(element);
        int capacity = size() + remainingCapacity();
        if (accepted) {
            log.info("QUEUE INSERTION on thread={} → accepted; queueSize={}/{}",
                    Thread.currentThread().getName(), size(), capacity);
        } else {
            log.warn("QUEUE FULL on thread={} → offer rejected; queueSize={}/{} (grow pool or reject next)",
                    Thread.currentThread().getName(), size(), capacity);
        }
        return accepted;
    }

    @Override
    public boolean offer(E element, long timeout, TimeUnit unit) throws InterruptedException {
        boolean accepted = super.offer(element, timeout, unit);
        if (accepted) {
            log.info("QUEUE INSERTION (timed) on thread={} → accepted; queueSize={}",
                    Thread.currentThread().getName(), size());
        }
        return accepted;
    }
}
