package com.example.concurrencylab;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StartupWalkthrough {

    private static final Logger log = LoggerFactory.getLogger(StartupWalkthrough.class);

    @Bean
    @ConditionalOnProperty(name = "lab.startup-walkthrough", havingValue = "true")
    ApplicationRunner printHowToRun() {
        return args -> log.info(
                """
                        Concurrency lab is up on port 8081.
                        Start at GET http://localhost:8081/lab
                        Compare sequential vs parallel: /lab/cf/sequential then /lab/cf/parallel
                        Watch thread names in this console (fixed-*, async-*, cf-*).
                        """);
    }
}
