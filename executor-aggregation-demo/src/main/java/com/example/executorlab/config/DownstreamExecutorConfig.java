package com.example.executorlab.config;

import com.example.executorlab.executor.LoggingBlockingQueue;
import com.example.executorlab.executor.LoggingRejectedExecutionHandler;
import com.example.executorlab.executor.LoggingThreadFactory;
import com.example.executorlab.executor.ObservableThreadPoolExecutor;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Wires a custom {@link ObservableThreadPoolExecutor} bean and shuts it down cleanly.
 */
@Configuration
public class DownstreamExecutorConfig {

    private static final Logger log = LoggerFactory.getLogger(DownstreamExecutorConfig.class);

    private final ExecutorPoolProperties properties;
    private ObservableThreadPoolExecutor executor;

    public DownstreamExecutorConfig(ExecutorPoolProperties properties) {
        this.properties = properties;
    }

    @Bean(name = "downstreamExecutor")
    public ObservableThreadPoolExecutor downstreamExecutor() {
        RejectedExecutionHandler policy = resolvePolicy(properties.getRejectionPolicy());

        executor = new ObservableThreadPoolExecutor(
                properties.getCorePoolSize(),
                properties.getMaxPoolSize(),
                properties.getKeepAliveSeconds(),
                TimeUnit.SECONDS,
                new LoggingBlockingQueue<>(properties.getQueueCapacity()),
                new LoggingThreadFactory(properties.getThreadNamePrefix()),
                new LoggingRejectedExecutionHandler(policy));

        // Allow core threads to time out as well (optional teaching knob)
        executor.allowCoreThreadTimeOut(false);

        log.info(
                "downstreamExecutor bean ready on thread={} policy={}",
                Thread.currentThread().getName(),
                properties.getRejectionPolicy());
        return executor;
    }

    @PreDestroy
    public void shutdown() {
        if (executor == null) {
            return;
        }
        log.info("SHUTDOWN begin on thread={} → calling shutdown()", Thread.currentThread().getName());
        executor.shutdown(); // reject new tasks; finish queued ones
        try {
            if (!executor.awaitTermination(properties.getShutdownAwaitSeconds(), TimeUnit.SECONDS)) {
                log.warn("SHUTDOWN timeout on thread={} → calling shutdownNow()",
                        Thread.currentThread().getName());
                executor.shutdownNow();
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    log.error("SHUTDOWN failed — pool did not terminate");
                }
            } else {
                log.info("SHUTDOWN complete on thread={}", Thread.currentThread().getName());
            }
        } catch (InterruptedException ex) {
            log.warn("SHUTDOWN interrupted on thread={} → shutdownNow()",
                    Thread.currentThread().getName());
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static RejectedExecutionHandler resolvePolicy(String name) {
        return switch (name == null ? "ABORT" : name.trim().toUpperCase()) {
            case "CALLER_RUNS" -> new ThreadPoolExecutor.CallerRunsPolicy();
            case "DISCARD" -> new ThreadPoolExecutor.DiscardPolicy();
            case "DISCARD_OLDEST" -> new ThreadPoolExecutor.DiscardOldestPolicy();
            default -> new ThreadPoolExecutor.AbortPolicy();
        };
    }
}
