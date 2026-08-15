package com.example.executorlab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Simulated latency for the three fake downstream microservices. */
@ConfigurationProperties(prefix = "app.downstream")
public class DownstreamLatencyProperties {

    private long pricingDelayMs = 800;
    private long inventoryDelayMs = 1000;
    private long shippingDelayMs = 600;

    public long getPricingDelayMs() {
        return pricingDelayMs;
    }

    public void setPricingDelayMs(long pricingDelayMs) {
        this.pricingDelayMs = pricingDelayMs;
    }

    public long getInventoryDelayMs() {
        return inventoryDelayMs;
    }

    public void setInventoryDelayMs(long inventoryDelayMs) {
        this.inventoryDelayMs = inventoryDelayMs;
    }

    public long getShippingDelayMs() {
        return shippingDelayMs;
    }

    public void setShippingDelayMs(long shippingDelayMs) {
        this.shippingDelayMs = shippingDelayMs;
    }
}
