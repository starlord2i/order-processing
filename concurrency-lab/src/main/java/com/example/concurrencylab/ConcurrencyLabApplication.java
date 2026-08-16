package com.example.concurrencylab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Standalone teaching app. It is intentionally not part of order-processing.
 *
 * <p>{@code @EnableAsync} lives on {@link com.example.concurrencylab.config.ExecutorConfig}
 * so the thread pools and async proxy setup stay in one place.
 */
@SpringBootApplication
public class ConcurrencyLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConcurrencyLabApplication.class, args);
    }
}
