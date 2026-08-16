package com.example.concurrencylab.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Three ideas live here:
 *
 * <ol>
 *   <li>{@link ExecutorService} — JDK thread pools you submit work to yourself.</li>
 *   <li>{@link ThreadPoolTaskExecutor} named {@code asyncExecutor} — the pool Spring
 *       uses when a method is annotated {@code @Async}.</li>
 *   <li>{@code completableExecutor} — the pool we pass into
 *       {@code CompletableFuture.supplyAsync(..., executor)} so blocking I/O does
 *       not land on {@code ForkJoinPool.commonPool()}.</li>
 * </ol>
 *
 * <p>{@code @EnableAsync} tells Spring to wrap beans in a proxy. A call from
 * <em>another</em> bean to {@code @Async} method goes to the proxy, which submits
 * the method body to {@link #getAsyncExecutor()} (or the executor named in
 * {@code @Async("beanName")}) and returns immediately.
 */
@Configuration
@EnableAsync
public class ExecutorConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(ExecutorConfig.class);

    /**
     * Default pool for {@code @Async} methods that do not name an executor.
     *
     * <p>Calling this {@code @Bean} method from {@link #getAsyncExecutor()} is safe:
     * Spring {@code @Configuration} classes are CGLIB-proxied, so you get the
     * singleton, not a second pool.
     */
    @Bean(name = "asyncExecutor")
    public ThreadPoolTaskExecutor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("async-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setKeepAliveSeconds(30);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        // If the queue is full, the caller thread runs the task (back-pressure)
        // instead of throwing RejectedExecutionException.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * Dedicated pool for CompletableFuture pipelines that simulate blocking I/O.
     * Never use the common ForkJoin pool for that — FJP threads are shared JVM-wide
     * and are sized for CPU-bound work (typically {@code Runtime.availableProcessors() - 1}).
     */
    @Bean(name = "completableExecutor")
    public ThreadPoolTaskExecutor completableExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("cf-");
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        executor.initialize();
        return executor;
    }

    /**
     * Classic JDK fixed pool: exactly 3 worker threads, unbounded LinkedBlockingQueue.
     * {@code submit()} returns a {@link java.util.concurrent.Future}.
     */
    @Bean(name = "fixedExecutor", destroyMethod = "shutdown")
    public ExecutorService fixedExecutor() {
        AtomicInteger n = new AtomicInteger(1);
        return Executors.newFixedThreadPool(3, runnable -> {
            Thread thread = new Thread(runnable, "fixed-" + n.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Tiny pool used to demonstrate rejection: 1 thread, queue size 1.
     * A third {@code execute()} with AbortPolicy throws RejectedExecutionException.
     */
    @Bean(name = "tinyExecutor", destroyMethod = "shutdown")
    public ExecutorService tinyExecutor() {
        return new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1),
                runnable -> {
                    Thread thread = new Thread(runnable, "tiny-worker");
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy());
    }

    @Override
    public Executor getAsyncExecutor() {
        return asyncExecutor();
    }

    /**
     * {@code @Async void} methods cannot put exceptions on a CompletableFuture.
     * Spring calls this handler instead — otherwise failures are easy to miss.
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Uncaught exception in @Async method {}", method.getName(), ex);
    }
}
