package com.example.orderprocessing.api.exception;

/**
 * Raised when order processing fails after retries / circuit-breaker fallbacks
 * have been exhausted or when an unexpected error occurs in the pipeline.
 */
public class OrderProcessingException extends RuntimeException {

    public OrderProcessingException(String message) {
        super(message);
    }

    public OrderProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
