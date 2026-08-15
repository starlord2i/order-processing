package com.example.executorlab.client;

/**
 * Result from one simulated downstream microservice call.
 */
public record DownstreamPayload(
        String service,
        String productId,
        String detail,
        long simulatedLatencyMs) {
}
