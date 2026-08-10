package com.example.orderprocessor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OrderProcessorApplication {

    private static final Logger log = LoggerFactory.getLogger(OrderProcessorApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(OrderProcessorApplication.class, args);
        log.info("Order processor service started");
    }
}
