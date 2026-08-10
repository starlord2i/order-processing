package com.example.orderprocessing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OrderProcessingApplication {

    private static final Logger log = LoggerFactory.getLogger(OrderProcessingApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(OrderProcessingApplication.class, args);
        log.info("Order Processing service started successfully");
    }
}
