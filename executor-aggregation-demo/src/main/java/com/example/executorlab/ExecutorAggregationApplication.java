package com.example.executorlab;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ExecutorAggregationApplication {

    private static final Logger log = LoggerFactory.getLogger(ExecutorAggregationApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(ExecutorAggregationApplication.class, args);
        log.info("Executor aggregation demo started on thread={}", Thread.currentThread().getName());
    }
}
