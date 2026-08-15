package com.example.executorlab.client;

import com.example.executorlab.config.DownstreamLatencyProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Three simulated slow downstream microservices (pricing, inventory, shipping).
 * Each method is intended to run on a pool worker via Callable submission.
 */
@Component
public class SimulatedDownstreamClient {

    private static final Logger log = LoggerFactory.getLogger(SimulatedDownstreamClient.class);

    private final DownstreamLatencyProperties latency;

    public SimulatedDownstreamClient(DownstreamLatencyProperties latency) {
        this.latency = latency;
    }

    public DownstreamPayload fetchPricing(String productId) {
        return invoke("pricing-service", productId, latency.getPricingDelayMs(),
                "price=" + (19.99 + productId.hashCode() % 50));
    }

    public DownstreamPayload fetchInventory(String productId) {
        return invoke("inventory-service", productId, latency.getInventoryDelayMs(),
                "stock=" + Math.abs(productId.hashCode() % 100));
    }

    public DownstreamPayload fetchShipping(String productId) {
        return invoke("shipping-service", productId, latency.getShippingDelayMs(),
                "etaDays=" + (1 + Math.abs(productId.hashCode() % 5)));
    }

    private DownstreamPayload invoke(String service, String productId, long delayMs, String detail) {
        // BREAKPOINT #CALLABLE-BODY — Thread.currentThread() should be downstream-pool-*
        log.info("DOWNSTREAM CALL START service={} productId={} on thread={}",
                service, productId, Thread.currentThread().getName());
        sleep(delayMs);
        DownstreamPayload payload = new DownstreamPayload(service, productId, detail, delayMs);
        log.info("DOWNSTREAM CALL END service={} productId={} on thread={} → {}",
                service, productId, Thread.currentThread().getName(), payload);
        return payload;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling downstream service", e);
        }
    }
}
