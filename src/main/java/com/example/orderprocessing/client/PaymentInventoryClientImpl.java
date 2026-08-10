package com.example.orderprocessing.client;

import com.example.orderprocessing.domain.model.Order;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Mock payment/inventory downstream client protected by Resilience4j
 * Retry and CircuitBreaker. Simulates intermittent failures so the
 * resilience policies can be observed locally.
 *
 * <p>Call chain: Retry → CircuitBreaker → remote call.
 * On open circuit or exhausted retries, {@link #authorizeAndReserveFallback}
 * returns a graceful degraded result.
 */
@Component
public class PaymentInventoryClientImpl implements PaymentInventoryClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentInventoryClientImpl.class);
    private static final String RESILIENCE_INSTANCE = "paymentInventoryService";

    private final double failureRate;

    public PaymentInventoryClientImpl(
            @Value("${app.client.failure-rate:0.3}") double failureRate) {
        this.failureRate = Math.max(0.0, Math.min(1.0, failureRate));
        log.info("PaymentInventoryClient initialized with simulated failureRate={}", this.failureRate);
    }

    @Override
    @Retry(name = RESILIENCE_INSTANCE)
    @CircuitBreaker(name = RESILIENCE_INSTANCE, fallbackMethod = "authorizeAndReserveFallback")
    public PaymentInventoryResult authorizeAndReserve(Order order) {
        log.info("Calling downstream payment/inventory service for orderId={}", order.getOrderId());

        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            log.warn("Simulated downstream failure for orderId={}", order.getOrderId());
            throw new DownstreamServiceException(
                    "Downstream payment/inventory service unavailable for order " + order.getOrderId());
        }

        // Simulate remote latency
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DownstreamServiceException("Interrupted while calling downstream service", e);
        }

        PaymentInventoryResult result = PaymentInventoryResult.success(order);
        log.info("Downstream call succeeded for orderId={}: {}", order.getOrderId(), result);
        return result;
    }

    /**
     * Graceful fallback invoked when the circuit is OPEN or retries are exhausted.
     * Keeps the order pipeline alive in a degraded (manual-review) mode.
     */
    @SuppressWarnings("unused")
    private PaymentInventoryResult authorizeAndReserveFallback(Order order, Throwable cause) {
        boolean circuitOpen = cause instanceof CallNotPermittedException;
        String reason = circuitOpen
                ? "circuit breaker OPEN – call not permitted"
                : "retries exhausted: " + cause.getMessage();

        log.error(
                "Fallback triggered for orderId={} (circuitOpen={}): {}",
                order.getOrderId(),
                circuitOpen,
                reason,
                cause);

        return PaymentInventoryResult.fallback(order, reason);
    }
}
