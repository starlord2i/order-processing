package com.example.orderprocessing.client;

import com.example.orderprocessing.domain.model.Order;

/**
 * Client abstraction for the external payment & inventory downstream service.
 */
public interface PaymentInventoryClient {

    /**
     * Authorize payment and reserve inventory for the given order.
     * Implementations apply Resilience4j Retry + CircuitBreaker.
     */
    PaymentInventoryResult authorizeAndReserve(Order order);
}
