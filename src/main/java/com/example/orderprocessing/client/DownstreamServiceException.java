package com.example.orderprocessing.client;

/**
 * Thrown when the mock payment/inventory downstream service fails.
 * Recorded by Resilience4j CircuitBreaker and Retry policies.
 */
public class DownstreamServiceException extends RuntimeException {

    public DownstreamServiceException(String message) {
        super(message);
    }

    public DownstreamServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
