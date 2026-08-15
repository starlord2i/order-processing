package com.example.executorlab.service;

import com.example.executorlab.api.dto.AggregationResponse;
import com.example.executorlab.client.DownstreamPayload;
import com.example.executorlab.client.SimulatedDownstreamClient;
import com.example.executorlab.executor.ObservableThreadPoolExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Fan-out to three downstream services on the custom ThreadPoolExecutor, then aggregate.
 */
@Service
public class DownstreamAggregationService {

    private static final Logger log = LoggerFactory.getLogger(DownstreamAggregationService.class);
    private static final long AGGREGATION_TIMEOUT_SECONDS = 10;

    private final ObservableThreadPoolExecutor executor;
    private final SimulatedDownstreamClient downstream;

    public DownstreamAggregationService(
            @Qualifier("downstreamExecutor") ObservableThreadPoolExecutor executor,
            SimulatedDownstreamClient downstream) {
        this.executor = executor;
        this.downstream = downstream;
    }

    public AggregationResponse aggregate(String productId) {
        log.info("AGGREGATION START productId={} on thread={} pool={}",
                productId, Thread.currentThread().getName(), executor.snapshot());

        long started = System.nanoTime();
        List<Callable<DownstreamPayload>> tasks = List.of(
                namedCallable("pricing", () -> downstream.fetchPricing(productId)),
                namedCallable("inventory", () -> downstream.fetchInventory(productId)),
                namedCallable("shipping", () -> downstream.fetchShipping(productId)));

        List<Future<DownstreamPayload>> futures = new ArrayList<>(tasks.size());
        try {
            for (Callable<DownstreamPayload> task : tasks) {
                // BREAKPOINT #SERVICE-SUBMIT — watch Futures accumulate; queue/pool grow
                futures.add(executor.submit(task));
            }

            List<DownstreamPayload> results = new ArrayList<>(futures.size());
            for (Future<DownstreamPayload> future : futures) {
                results.add(future.get(AGGREGATION_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }

            long elapsedMs = (System.nanoTime() - started) / 1_000_000;
            AggregationResponse response = AggregationResponse.from(productId, results, elapsedMs, executor.snapshot());
            log.info("AGGREGATION END productId={} on thread={} elapsedMs={} → {}",
                    productId, Thread.currentThread().getName(), elapsedMs, response);
            return response;
        } catch (RejectedExecutionException ex) {
            cancelAll(futures);
            log.error("AGGREGATION REJECTED productId={} on thread={}",
                    productId, Thread.currentThread().getName(), ex);
            throw new DownstreamAggregationException(
                    "Downstream executor saturated — task rejected. Try again or enlarge the pool.", ex);
        } catch (TimeoutException ex) {
            cancelAll(futures);
            throw new DownstreamAggregationException("Downstream aggregation timed out", ex);
        } catch (InterruptedException ex) {
            cancelAll(futures);
            Thread.currentThread().interrupt();
            throw new DownstreamAggregationException("Downstream aggregation interrupted", ex);
        } catch (ExecutionException ex) {
            cancelAll(futures);
            throw new DownstreamAggregationException(
                    "Downstream call failed: " + ex.getCause().getMessage(), ex.getCause());
        }
    }

    /**
     * Fire {@code taskCount} no-op slow tasks to saturate the pool (for rejection demos).
     */
    public int saturate(int taskCount, long sleepMs) {
        log.info("SATURATE begin taskCount={} sleepMs={} on thread={} pool={}",
                taskCount, sleepMs, Thread.currentThread().getName(), executor.snapshot());
        int accepted = 0;
        for (int i = 0; i < taskCount; i++) {
            final int idx = i;
            try {
                executor.execute(() -> {
                    log.info("SATURATE task#{} running on thread={}", idx, Thread.currentThread().getName());
                    try {
                        Thread.sleep(sleepMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                accepted++;
            } catch (RejectedExecutionException ex) {
                log.error("SATURATE rejection at task#{} on thread={}", idx, Thread.currentThread().getName());
                break;
            }
        }
        log.info("SATURATE end accepted={}/{} on thread={} pool={}",
                accepted, taskCount, Thread.currentThread().getName(), executor.snapshot());
        return accepted;
    }

    public ObservableThreadPoolExecutor.PoolSnapshot poolSnapshot() {
        return executor.snapshot();
    }

    private static Callable<DownstreamPayload> namedCallable(String name, Callable<DownstreamPayload> delegate) {
        return new Callable<>() {
            @Override
            public DownstreamPayload call() throws Exception {
                // BREAKPOINT #CALLABLE-CALL — entry of each fan-out task on a pool thread
                log.info("CALLABLE ENTER name={} on thread={}", name, Thread.currentThread().getName());
                DownstreamPayload result = delegate.call();
                log.info("CALLABLE EXIT name={} on thread={}", name, Thread.currentThread().getName());
                return result;
            }

            @Override
            public String toString() {
                return "DownstreamCallable[" + name + "]";
            }
        };
    }

    private static void cancelAll(List<Future<DownstreamPayload>> futures) {
        for (Future<?> future : futures) {
            future.cancel(true);
        }
    }
}
