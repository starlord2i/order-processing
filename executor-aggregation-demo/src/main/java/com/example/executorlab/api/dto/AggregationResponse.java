package com.example.executorlab.api.dto;

import com.example.executorlab.client.DownstreamPayload;
import com.example.executorlab.executor.ObservableThreadPoolExecutor;

import java.util.List;

public record AggregationResponse(
        String productId,
        List<DownstreamPayload> downstreamResults,
        long wallClockMs,
        ObservableThreadPoolExecutor.PoolSnapshot pool) {

    public static AggregationResponse from(
            String productId,
            List<DownstreamPayload> results,
            long wallClockMs,
            ObservableThreadPoolExecutor.PoolSnapshot pool) {
        return new AggregationResponse(productId, List.copyOf(results), wallClockMs, pool);
    }
}
