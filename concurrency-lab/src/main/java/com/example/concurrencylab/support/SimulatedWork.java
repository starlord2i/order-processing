package com.example.concurrencylab.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stands in for a blocking downstream call (HTTP, JDBC, sleep). Blocking is
 * intentional: it makes thread-pool behaviour visible in logs and timings.
 */
@Component
public class SimulatedWork {

    private final long delayMs;

    public SimulatedWork(@Value("${lab.delay-ms}") long delayMs) {
        this.delayMs = delayMs;
    }

    public long delayMs() {
        return delayMs;
    }

    public void block(String label) {
        block(delayMs, label);
    }

    public void block(long millis, String label) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during " + label, ex);
        }
    }
}
